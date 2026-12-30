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

import com.aeongames.edi.utils.web.DownloadResult.Status;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URL;
import java.nio.channels.ClosedByInterruptException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

/**
 * the listener gets one end, only once, and nothing after it.
 */
@Timeout(20)
class ProgressListenerTest {

    private ServerSocket server;

    @BeforeEach
    void startServer() throws Exception {
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(() -> {
            try (var client = server.accept()) {
                var in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1));
                String path = in.readLine().split(" ")[1];
                while (!in.readLine().isEmpty()) {
                    //only the end of the request is important
                }
                var out = client.getOutputStream();
                out.write(switch (path) {
                    case "/good" -> "HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\n12345".getBytes(StandardCharsets.ISO_8859_1);
                    case "/flows" -> "HTTP/1.1 200 OK\r\nContent-Length: 200000000\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1);
                    default -> "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1);
                });
                while (path.equals("/flows")) {
                    out.write(new byte[1000]);
                }
            } catch (IOException closed) {
                //expected when the client leaves or the test ends
            }
        });
    }

    @AfterEach
    void stopServer() throws IOException {
        server.close();
    }

    private URL url(String path) throws IOException {
        return URI.create("http://127.0.0.1:" + server.getLocalPort() + path).toURL();
    }

    private static class Recorder implements ProgressListener {

        final List<DownloadResult> ends = new CopyOnWriteArrayList<>();
        final List<Thread> threads = new CopyOnWriteArrayList<>();
        final CountDownLatch started = new CountDownLatch(1);
        volatile boolean progressAfterTheEnd = false;
        volatile boolean canWait = false;

        @Override
        public void progress(long downloaded, long total) {
            progressAfterTheEnd |= !ends.isEmpty();
            if (downloaded > 0) {
                started.countDown();
            }
        }

        @Override
        public void finished(DownloadResult result) {
            canWait = !Thread.currentThread().isInterrupted();
            ends.add(result);
            threads.add(Thread.currentThread());
        }

        void check(DownloadResult.Status status, Throwable error, Thread thread) {
            assertEquals(1, ends.size());
            assertEquals(status, ends.getFirst().getStatus());
            assertSame(error, ends.getFirst().getError());
            assertEquals(List.of(thread), threads);
            assertTrue(canWait, "the listener could not wait for anything");
            assertFalse(progressAfterTheEnd);
        }
    }

    @Test
    void itFinishes() throws Exception {
        var recorder = new Recorder();
        assertEquals(5, new LinkReader("Test").read(url("/good"), recorder).length);
        recorder.check(Status.COMPLETED, null, Thread.currentThread());
    }

    @Test
    void itFails() {
        var recorder = new Recorder();
        var error = assertThrows(IOException.class, () -> new LinkReader("Test").read(url("/missing"), recorder));
        recorder.check(Status.FAILED, error, Thread.currentThread());
    }

    @RepeatedTest(20)
    void itIsCancelledAndThenItIsSilent() throws Exception {
        var recorder = new Recorder();
        var errors = new CopyOnWriteArrayList<Throwable>();
        var link = url("/flows");
        var reader = new Thread(() -> {
            try {
                new LinkReader("Test").read(link, recorder);
            } catch (Throwable ex) {
                errors.add(ex);
            }
        });
        reader.start();
        assertTrue(recorder.started.await(5, TimeUnit.SECONDS));
        reader.interrupt();
        reader.join(2_000);
        Thread.sleep(30);
        assertInstanceOf(ClosedByInterruptException.class, errors.getFirst());
        recorder.check(Status.CANCELLED, null, reader);
    }

    @Test
    void theCancelWaitsForTheLastProgress() throws Exception {
        var events = new CopyOnWriteArrayList<String>();
        var inside = new CountDownLatch(1);
        var link = url("/flows");
        var reader = new Thread(() -> assertThrows(ClosedByInterruptException.class, () -> new LinkReader("Test").read(link, new ProgressListener() {
            @Override
            public void progress(long downloaded, long total) {
                if (downloaded > 0) {
                    events.add("progress starts");
                    inside.countDown();
                    long end = System.nanoTime() + 300_000_000;
                    while (System.nanoTime() < end) {
                        Thread.onSpinWait(); //the interruption does not stop it
                    }
                    events.add("progress ends");
                }
            }

            @Override
            public void finished(DownloadResult result) {
                events.add(result.getStatus().toString());
            }
        })));
        reader.start();
        assertTrue(inside.await(5, TimeUnit.SECONDS));
        reader.interrupt();
        reader.join(3_000);
        Thread.sleep(400);
        assertEquals(List.of("progress starts", "progress ends", "CANCELLED"), events);
    }

    @Test
    void anErrorOfTheListenerDoesNotHideTheRealOne() {
        var own = new IllegalStateException("test");
        var error = assertThrows(IOException.class, () -> new LinkReader("Test").read(url("/missing"), new ProgressListener() {
            @Override
            public void progress(long downloaded, long total) {
            }

            @Override
            public void finished(DownloadResult result) {
                throw own;
            }
        }));
        assertArrayEquals(new Throwable[]{own}, error.getSuppressed());
    }
}
