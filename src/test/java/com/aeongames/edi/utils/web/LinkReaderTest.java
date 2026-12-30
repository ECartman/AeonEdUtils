/* 
 *  Copyright © 2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.web;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class LinkReaderTest {

    private static final int SIZE = 100_000;
    private final byte[] data = new byte[SIZE];
    private final List<String> agents = new CopyOnWriteArrayList<>();
    private ServerSocket server;

    @BeforeEach
    void startServer() throws Exception {
        new Random(1).nextBytes(data);
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        startDaemon(() -> {
            while (true) {
                var client = server.accept();
                startDaemon(() -> {
                    try (client) {
                        var in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1));
                        String path = in.readLine().split(" ")[1];
                        for (String line = in.readLine(); !line.isEmpty(); line = in.readLine()) {
                            if (line.startsWith("User-Agent:")) {
                                agents.add(line.substring(12));
                            }
                        }
                        var out = client.getOutputStream();
                        String size = "Content-Length: " + SIZE + "\r\n";
                        String head = switch (path) {
                            case "/data", "/cut" -> "200 OK\r\n" + size;
                            case "/nosize" -> "200 OK\r\n";
                            case "/empty" -> "200 OK\r\nContent-Length: 0\r\n";
                            case "/moved" -> "302 Found\r\nContent-Length: 0\r\nLocation: data\r\n";
                            case "/loop" -> "302 Found\r\nContent-Length: 0\r\nLocation: /loop\r\n";
                            case "/slow" -> {
                                Thread.sleep(3_000);
                                yield "200 OK\r\n" + size;
                            }
                            default -> "404 Not Found\r\nContent-Length: 0\r\n";
                        };
                        out.write(("HTTP/1.1 " + head + "Connection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                        if (head.startsWith("200") && !path.equals("/empty")) {
                            out.write(data, 0, path.equals("/cut") ? SIZE / 2 : SIZE);
                        }
                        out.flush();
                    }
                });
            }
        });
    }

    private interface Task {

        void run() throws Exception;
    }

    private static void startDaemon(Task task) {
        var thread = new Thread(() -> {
            try {
                task.run();
            } catch (Exception closed) {
                //expected when the client leaves or the test ends
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    @AfterEach
    void stopServer() throws IOException {
        server.close();
    }

    private static URL url(String link) throws IOException {
        return URI.create(link).toURL();
    }

    private byte[] read(LinkReader reader, String path) throws IOException {
        return reader.read(url("http://127.0.0.1:" + server.getLocalPort() + path));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/data", "/nosize", "/moved"})
    void readsTheCompleteData(String path) throws Exception {
        assertArrayEquals(data, read(new LinkReader("test"), path));
        assertEquals("Mozilla/5.0 (compatible; test)", agents.getFirst());
    }

    @Test
    void anEmptyFileIsNotAnError() throws Exception {
        assertEquals(0, read(new LinkReader("test"), "/empty").length);
    }

    @Test
    void halfOfTheDataIsAnError() {
        var error = assertThrows(IOException.class, () -> read(new LinkReader("test"), "/cut"));
        assertTrue(error.getMessage().contains("50000 of 100000"), error.getMessage());
    }

    @Test
    void theErrorTellsTheAnswerOfTheServer() {
        var error = assertThrows(IOException.class, () -> read(new LinkReader("test"), "/missing"));
        assertTrue(error.getMessage().contains("404"), error.getMessage());
    }

    @Test
    void aSlowServerIsAnError() {
        assertThrows(SocketTimeoutException.class, () -> read(new LinkReader("test", 300, SIZE), "/slow"));
    }

    @Test
    void redirectionsHaveALimit() {
        assertThrows(IOException.class, () -> read(new LinkReader("test"), "/loop"));
        assertEquals(6, agents.size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/data", "/nosize"})
    void theSizeHasALimit(String path) throws Exception {
        assertEquals(SIZE, read(new LinkReader("test", 5_000, SIZE), path).length);
        assertThrows(IOException.class, () -> read(new LinkReader("test", 5_000, SIZE - 1), path));
        assertEquals(SIZE, read(new LinkReader("test", 5_000, Integer.MAX_VALUE), path).length);
    }

    @Test
    void redirectionsCanOnlyGoToASafeLink() throws Exception {
        assertEquals("https://example.com/b", LinkReader.redirect(url("http://example.com/a"), "https://example.com/b").toString());
        assertEquals("https://example.com/x/b?c=1", LinkReader.redirect(url("https://example.com/x/a"), "b?c=1").toString());
        assertThrows(IOException.class, () -> LinkReader.redirect(url("https://example.com/a"), "http://example.com/a"));
        assertThrows(IOException.class, () -> LinkReader.redirect(url("http://example.com/a"), "file:///a.txt"));
        assertThrows(IOException.class, () -> LinkReader.redirect(url("http://example.com/a"), "unknown:a"));
    }

    @Test
    void readsALinkToAFile(@TempDir Path folder) throws Exception {
        Path file = Files.write(folder.resolve("a file.bin"), data);
        assertArrayEquals(data, new LinkReader("test").read(file.toUri().toURL()));
    }

    @Test
    void aFolderIsAnError(@TempDir Path folder) throws Exception {
        Path inside = Files.createDirectory(folder.resolve("a folder"));
        var error = assertThrows(IOException.class, () -> new LinkReader("test").read(inside.toUri().toURL()));
        assertTrue(error.getMessage().contains("folder"), error.getMessage());
        assertThrows(IOException.class, () -> new LinkReader("test").read(inside.resolve("missing").toUri().toURL()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/data", "/nosize", "/moved", "/empty"})
    void reportsTheProgress(String path) throws IOException {
        var parts = new ArrayList<Long>();
        long size = path.equals("/nosize") ? -1 : path.equals("/empty") ? 0 : SIZE;
        byte[] result = new LinkReader("test").read(url("http://127.0.0.1:" + server.getLocalPort() + path), new ProgressOnly((downloaded, total) -> {
            assertEquals(size, total);
            parts.add(downloaded);
        }));
        assertEquals(0, parts.get(0));
        assertEquals(result.length, parts.get(parts.size() - 1));
        assertEquals(parts.stream().distinct().sorted().toList(), parts);
        assertTrue(path.equals("/empty") || parts.size() > 2, "calls: " + parts.size());
    }

    @Test
    void errorsAreNotReportedAsProgress() {
        var calls = new ArrayList<Long>();
        var link = "http://127.0.0.1:" + server.getLocalPort();
        assertThrows(IOException.class, () -> new LinkReader("test").read(url(link + "/missing"), new ProgressOnly((downloaded, total) -> calls.add(downloaded))));
        assertEquals(List.of(), calls);
        assertThrows(IOException.class, () -> new LinkReader("test").read(url(link + "/cut"), new ProgressOnly((downloaded, total) -> calls.add(downloaded))));
        assertEquals(SIZE / 2, calls.get(calls.size() - 1));
        assertThrows(NullPointerException.class, () -> new LinkReader("test").read(url(link + "/data"), null));
    }

    @Test
    void checksItsValues() {
        assertThrows(NullPointerException.class, () -> new LinkReader(null));
        assertThrows(IllegalArgumentException.class, () -> new LinkReader("test", 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new LinkReader("test", 1, 0));
    }

    @Test
    void theStackOfAnErrorTellsWhoCalledIt() {
        var error = assertThrows(IOException.class, () -> new LinkReader("Test").read(URI.create("file:///missing/file.png").toURL()));
        var lines = Arrays.stream(error.getStackTrace()).map(StackTraceElement::toString).toList();
        int divider = lines.indexOf("-------- called by the thread.(" + Thread.currentThread().getName() + ")");
        assertTrue(divider > 0, lines::toString);
        assertTrue(lines.subList(0, divider).stream().noneMatch(line -> line.contains("LinkReaderTest")), lines::toString);
        assertTrue(lines.subList(divider, lines.size()).stream().anyMatch(line -> line.contains("LinkReaderTest")), lines::toString);
    }
}
