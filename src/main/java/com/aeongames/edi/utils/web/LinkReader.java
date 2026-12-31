/* 
 *  Copyright © 2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.web;

import com.aeongames.edi.utils.web.DownloadResult.Status;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.nio.channels.ClosedByInterruptException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Reads the data of a link into memory. If the server reports the size and
 * something is missing, it is an error.
 * <p>
 * Some servers do not report the size, and close the connection at the end. If
 * that connection closes too early, nobody can notice it here. So check the
 * data if it must be complete.
 * <p>
 * It follows the redirections, also from http to https, but never from https to
 * http, because that is not safe. A link to a local file (file:) also works,
 * but a server cannot redirect to one.
 * <p>
 * To cancel a read, interrupt the thread that called it. The read ends and the
 * connection closes, also if the server is silent.
 *
 * @author Eduardo Vindas
 */
public final class LinkReader {

    /**
     * The time to wait for the server, in milliseconds.
     */
    public static final int DEFAULT_TIMEOUT = 15_000;
    /**
     * The maximum size of the data, in bytes: 256 MB (256 * 1024 * 1024).
     */
    public static final int DEFAULT_MAX_SIZE = 268_435_456;
    /**
     * The largest array that every Java can create, minus the byte that is used
     * to notice that the data is too large.
     */
    private static final int LARGEST_ARRAY = Integer.MAX_VALUE - 9;
    private static final int MAX_REDIRECTIONS = 5;

    private final String userAgent;
    private final int timeout;
    private final int maxSize;

    /**
     * Creates a reader with the default time and size.
     *
     * @param programName the name that the server gets. Many servers do not
     * accept the default name of Java.
     */
    public LinkReader(String programName) {
        this(programName, DEFAULT_TIMEOUT, DEFAULT_MAX_SIZE);
    }

    /**
     * Creates a reader.
     *
     * @param programName the name that the server gets. Many servers do not
     * accept the default name of Java.
     * @param timeout the milliseconds to wait for the connection, and for each
     * part of the data. It is not the limit of the whole download.
     * @param maxSize the maximum size of the data, in bytes.
     */
    public LinkReader(String programName, int timeout, int maxSize) {
        Objects.requireNonNull(programName, "The program name cannot be null");
        if (timeout <= 0 || maxSize <= 0) {
            throw new IllegalArgumentException("The timeout and the maximum size must be more than 0");
        }
        this.userAgent = "Mozilla/5.0 (compatible; " + programName + ")";
        this.timeout = timeout;
        this.maxSize = Math.min(maxSize, LARGEST_ARRAY);
    }

    /**
     * Reads the link. This method waits for the network, so do not call it from
     * the thread of the window.
     *
     * @param link the link to read.
     * @return the complete data.
     * @throws ClosedByInterruptException if the thread was interrupted.
     * @throws IOException if the server does not answer in time or answers with
     * an error, or if the data is not complete or too large.
     */
    public byte[] read(URL link) throws IOException {
        return read(link, new ProgressListener() {
            @Override
            public void progress(long downloaded, long total) {
                //nobody asked for it
            }

            @Override
            public void finished(DownloadResult result) {
                //the caller gets the data or the error
            }
        });
    }

    /**
     * The same as {@link #read(URL)}, but it also reports the progress.
     *
     * @param link the link to read.
     * @param listener called once when the server answers, and then after each
     * part of the data. At the end, it also gets the result.
     * @return the complete data.
     * @throws ClosedByInterruptException if the thread was interrupted.
     * @throws IOException if the server does not answer in time or answers with
     * an error, or if the data is not complete or too large.
     */
    public byte[] read(URL link, ProgressListener listener) throws IOException {
        Objects.requireNonNull(listener, "The listener cannot be null");
        Objects.requireNonNull(link, "The link cannot be null");
        //A normal thread ignores the interruption while it waits for the server.
        //A virtual one closes its connection.
        var progress = new ProgressGate(listener);
        var download = new FutureTask<>(() -> download(link, progress));
        Thread.ofVirtual().name("LinkReader").start(download);
        byte[] data;
        try {
            data = download.get();
        } catch (InterruptedException ex) {
            download.cancel(true);
            var cancelled = new ClosedByInterruptException();
            try {
                progress.close();
                notifyEnd(listener, new DownloadResult(Status.CANCELLED), cancelled);
            } finally {
                Thread.currentThread().interrupt();
            }
            throw cancelled;
        } catch (ExecutionException ex) {
            addCaller(ex.getCause());
            var result = new DownloadResult(Status.FAILED);
            result.setError(ex.getCause());
            notifyEnd(listener, result, ex.getCause());
            switch (ex.getCause()) {
                case IOException error ->
                    throw error;
                case RuntimeException error ->
                    throw error;
                case Error error ->
                    throw error;
                default ->
                    throw new IOException(ex.getCause());
            }
        }
        listener.finished(new DownloadResult(Status.COMPLETED));
        return data;
    }

    /**
     * Adds the stack of the caller to the error, after a line that divides both
     * threads. The error happened in the thread of the download, so its own
     * stack does not tell who called read.
     */
    private static void addCaller(Throwable error) {
        var caller = new Throwable().getStackTrace();
        var complete = new ArrayList<>(List.of(error.getStackTrace()));
        complete.add(new StackTraceElement("-------- called by the thread", "", Thread.currentThread().getName(), -1));
        //the first one is this method
        complete.addAll(List.of(caller).subList(1, caller.length));
        error.setStackTrace(complete.toArray(StackTraceElement[]::new));
    }

    /**
     * Reports the end. An error of the listener must not hide the reason why
     * the read ended.
     */
    private static void notifyEnd(ProgressListener listener, DownloadResult result, Throwable reason) {
        try {
            listener.finished(result);
        } catch (RuntimeException ex) {
            if (ex != reason) {
                reason.addSuppressed(ex);
            }
        }
    }

    /**
     * Sends the progress to the listener until it is closed. The download can
     * still be running for a moment after it was cancelled.
     */
    private static final class ProgressGate {

        private final ReentrantLock lock = new ReentrantLock();
        private ProgressListener listener;

        private ProgressGate(ProgressListener listener) {
            this.listener = listener;
        }

        private void progress(long downloaded, long total) {
            lock.lock();
            try {
                if (listener != null) {
                    listener.progress(downloaded, total);
                }
            } finally {
                lock.unlock();
            }
        }

        private void close() {
            lock.lock();
            try {
                listener = null;
            } finally {
                lock.unlock();
            }
        }
    }

    /**
     * Reads the data. It runs in the thread of the download.
     */
    private byte[] download(URL link, ProgressGate listener) throws IOException {
        URLConnection connection = connect(link);
        try {
            long expected = connection.getContentLengthLong();
            if (expected > maxSize) {
                throw tooLarge();
            }
            byte[] data;
            try (var stream = new ProgressStream(connection.getInputStream(), expected, listener)) {
                data = stream.readNBytes(maxSize + 1);
            }
            if (data.length > maxSize) {
                throw tooLarge();
            }
            if (expected >= 0 && data.length < expected) {
                throw notComplete(data.length, expected, null);
            }
            return data;
        } finally {
            disconnect(connection);
        }
    }

    /**
     * Opens the connection, and follows the redirections.
     */
    private URLConnection connect(URL link) throws IOException {
        for (int i = 0; i <= MAX_REDIRECTIONS; i++) {
            URLConnection connection = link.openConnection();
            connection.setConnectTimeout(timeout);
            connection.setReadTimeout(timeout);
            if (!(connection instanceof HttpURLConnection http)) {
                if (isFolder(link)) {
                    throw new IOException("The link is a folder");
                }
                return connection;
            }
            http.setRequestProperty("User-Agent", userAgent);
            http.setInstanceFollowRedirects(false);
            boolean connected = false;
            try {
                int response = http.getResponseCode();
                String location = http.getHeaderField("Location");
                if (response / 100 == 2) {
                    connected = true;
                    return http;
                } else if (response / 100 != 3 || location == null) {
                    throw new IOException("The server answered with the error " + response);
                }
                link = redirect(link, location);
            } finally {
                if (!connected) {
                    http.disconnect();
                }
            }
        }
        throw new IOException("The link has too many redirections");
    }

    /**
     * Finds the new link, and checks that it is safe.
     *
     * @param from the link that was read.
     * @param location the new location. It can be relative.
     * @return the new link.
     * @throws IOException if the new location is not valid or not safe.
     */
    @SuppressWarnings("deprecation") //URI does not accept some links that the servers use.
    static URL redirect(URL from, String location) throws IOException {
        URL target;
        try {
            target = new URL(from, location);
        } catch (MalformedURLException ex) {
            throw new IOException("The server sent a location that is not valid", ex);
        }
        boolean isSecure = "https".equalsIgnoreCase(target.getProtocol());
        if (!isSecure && !"http".equalsIgnoreCase(target.getProtocol())) {
            throw new IOException("The server sent a location that is not a web link");
        }
        if (!isSecure && "https".equalsIgnoreCase(from.getProtocol())) {
            throw new IOException("The server sent a secure link to one that is not secure");
        }
        return target;
    }

    /**
     * Checks if a link is a folder. For a folder, Java returns the names of its
     * files as if they were the data.
     */
    private static boolean isFolder(URL link) {
        if (!"file".equalsIgnoreCase(link.getProtocol())) {
            return false;
        }
        try {
            return Files.isDirectory(Path.of(new URI(link.toString().replace(" ", "%20"))));
        } catch (URISyntaxException | IllegalArgumentException | FileSystemNotFoundException ex) {
            return false; //if it is not valid, the error comes when it is read.
        }
    }

    /**
     * Reports the data that passes through it.
     */
    private static final class ProgressStream extends FilterInputStream {

        private final long total;
        private final ProgressGate listener;
        private long downloaded = 0;

        private ProgressStream(InputStream source, long total, ProgressGate listener) {
            super(source);
            this.total = total;
            this.listener = listener;
            listener.progress(0, total);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int amount;
            try {
                amount = super.read(buffer, offset, length);
            } catch (IOException ex) {
                //Since Java 25, Java notices it first, but its message does not tell the size.
                if (downloaded < total && "Premature EOF".equals(ex.getMessage())) {
                    throw notComplete(downloaded, total, ex);
                }
                throw ex;
            }
            if (Thread.currentThread().isInterrupted()) {
                throw new ClosedByInterruptException();
            }
            if (amount > 0) {
                downloaded += amount;
                listener.progress(downloaded, total);
            }
            return amount;
        }
    }

    private static IOException notComplete(long downloaded, long expected, IOException cause) {
        return new IOException(String.format("The connection was closed before the end: %d of %d bytes", downloaded, expected), cause);
    }

    private IOException tooLarge() {
        return new IOException(String.format("The data is larger than the limit of %d bytes", maxSize));
    }

    private static void disconnect(URLConnection connection) {
        if (connection instanceof HttpURLConnection http) {
            http.disconnect();
        }
    }
}
