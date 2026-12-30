/*
 *
 * Copyright © 2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.edi.utils.web;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.channels.ClosedByInterruptException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * a read that is interrupted ends at once, and closes its connection.
 */
@Timeout(20)
class LinkReaderCancelTest {

    private final CountDownLatch waiting = new CountDownLatch(1);
    private final CountDownLatch clientLeft = new CountDownLatch(1);
    private ServerSocket server;

    @BeforeEach
    void startServer() throws Exception {
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(this::answer);
    }

    @AfterEach
    void stopServer() throws IOException {
        server.close();
    }

    private void answer() {
        try (var client = server.accept()) {
            var in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1));
            String path = in.readLine().split(" ")[1];
            while (!in.readLine().isEmpty()) {
                //only the end of the request is important
            }
            var out = client.getOutputStream();
            String head = switch (path) {
                case "/size", "/flows" -> "Content-Length: 100000000\r\n\r\n12345";
                case "/chunks" -> "Transfer-Encoding: chunked\r\n\r\n5\r\n12345\r\n";
                case "/nosize" -> "Connection: close\r\n\r\n12345";
                default -> "";
            };
            if (!head.isEmpty()) {
                out.write(("HTTP/1.1 200 OK\r\n" + head).getBytes(StandardCharsets.ISO_8859_1));
            }
            if (path.equals("/flows")) {
                Thread.ofVirtual().start(() -> {
                    try {
                        while (true) {
                            out.write(new byte[100]);
                            Thread.sleep(5);
                        }
                    } catch (IOException | InterruptedException closed) {
                        clientLeft.countDown();
                    }
                });
            }
            waiting.countDown();
            try {
                if (in.read() < 0) {
                    clientLeft.countDown();
                }
            } catch (IOException closed) {
                clientLeft.countDown();
            }
        } catch (IOException closed) {
            //expected when the test ends
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/size", "/chunks", "/nosize", "/noanswer", "/flows"})
    void theConnectionClosesAtOnce(String path) throws Exception {
        var link = URI.create("http://127.0.0.1:" + server.getLocalPort() + path).toURL();
        var error = new AtomicReference<Throwable>();
        var interrupted = new AtomicBoolean();
        var reports = new AtomicInteger();
        var reader = new Thread(() -> {
            try {
                new LinkReader("Test").read(link, new ProgressOnly((downloaded, total) -> reports.incrementAndGet()));
            } catch (IOException ex) {
                error.set(ex);
            }
            interrupted.set(Thread.currentThread().isInterrupted());
        });
        reader.start();
        assertTrue(waiting.await(5, TimeUnit.SECONDS));
        Thread.sleep(300);

        reader.interrupt();
        reader.join(1_000);
        assertFalse(reader.isAlive(), "the read did not end");
        assertInstanceOf(ClosedByInterruptException.class, error.get());
        assertTrue(interrupted.get(), "the thread must still know that it was interrupted");
        assertTrue(clientLeft.await(2, TimeUnit.SECONDS), "the connection is still open");

        int last = reports.get();
        Thread.sleep(200);
        assertEquals(last, reports.get(), "it still reports the progress");
    }

    @Test
    void aThreadThatWasInterruptedBeforeDoesNotRead() throws Exception {
        var link = URI.create("http://127.0.0.1:" + server.getLocalPort() + "/size").toURL();
        Thread.currentThread().interrupt();
        try {
            assertThrows(ClosedByInterruptException.class, () -> new LinkReader("Test").read(link));
        } finally {
            assertTrue(Thread.interrupted());
        }
    }

    @Test
    void theErrorsOfTheListenerAreNotLost() throws Exception {
        var link = URI.create("http://127.0.0.1:" + server.getLocalPort() + "/size").toURL();
        var error = new IllegalStateException("test");
        assertSame(error, assertThrows(IllegalStateException.class, () -> new LinkReader("Test").read(link, new ProgressOnly((downloaded, total) -> {
            throw error;
        }))));
        assertTrue(clientLeft.await(2, TimeUnit.SECONDS), "the connection is still open");
    }
}
