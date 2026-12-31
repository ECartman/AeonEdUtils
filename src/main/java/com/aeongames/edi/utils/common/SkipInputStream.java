/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.common;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

/**
 * Reads UTF-16 or UTF-32 text as one byte for each character. The other bytes
 * are skipped, so it is only for text whose characters fit in one byte, like
 * Base64.
 *
 * @author Eduardo Vindas
 */
public class SkipInputStream extends InputStream {

    /**
     * The maximum number of characters to read at once.
     */
    private static final int MAX_CHARACTERS = 16 * 1024;
    /**
     * The character set of the text.
     */
    private final transient Charset DataCharset;
    /**
     * True if the highest byte of each character is the first one.
     */
    private transient boolean isBigEndian;
    /**
     * The bytes of each character.
     */
    private final transient int BytesperData;
    /**
     * The stream with the text.
     */
    private final InputStream wrappedstream;
    /**
     * True if the start of the stream was already checked for a byte order
     * mark.
     */
    private boolean started = false;
    /**
     * The first character, if it was read while looking for the byte order
     * mark.
     */
    private byte[] pending = {};
    /**
     * The values of started and pending when {@link #mark(int)} was called.
     */
    private boolean markedStarted = false;
    private byte[] markedPending = pending;

    /**
     * Creates a stream that decodes Base64 text, and calculates the digest of
     * the decoded data at the same time.
     *
     * @param toWrap the stream with the text.
     * @param charEncoding the character set of the text.
     * @param digester calculates the digest. It is not reset here, so it must
     * be new or already reset.
     * @return the stream with the decoded data.
     */
    public static final DigestInputStream getWrappedStream(InputStream toWrap, Charset charEncoding, MessageDigest digester) {
        var base64Decoded = Base64.getDecoder()
                .wrap(new SkipInputStream(toWrap, charEncoding));
        DigestInputStream digestStream = new DigestInputStream(base64Decoded, digester);
        return digestStream;
    }

    /**
     * Creates the stream.
     *
     * @param IS the stream with the text.
     * @param charset the character set of the text.
     */
    public SkipInputStream(InputStream IS, Charset charset) {
        wrappedstream = IS;
        //The average size is wrong for the character sets where only some characters use more bytes.
        BytesperData = "AA".getBytes(charset).length - "A".getBytes(charset).length;
        DataCharset = charset;
        isBigEndian = CharsetCompatibilityChecker.RemoveBOM(DataCharset, String.valueOf('A').getBytes(charset));
    }

    /**
     * Reads the byte order mark, if there is one. It is not part of the text,
     * and it tells the real order of the bytes.
     */
    private void readByteOrderMark() throws IOException {
        if (started) {
            return;
        }
        started = true;
        if (BytesperData == 1) {
            return;
        }
        byte[] first = wrappedstream.readNBytes(BytesperData);
        byte[] mark = new byte[BytesperData];
        mark[BytesperData - 2] = (byte) 0xFE;
        mark[BytesperData - 1] = (byte) 0xFF;
        if (Arrays.equals(first, mark)) {
            isBigEndian = true;
        } else if (Arrays.equals(first, ByteUtils.reverse(mark))) {
            isBigEndian = false;
        } else {
            pending = first;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int read() throws IOException {
        var data = new byte[1];
        return read(data, 0, 1) == -1 ? -1 : data[0] & 0xFF;
    }

    /**
     * {@inheritDoc}
     *
     * @return the amount of characters, not of bytes.
     */
    @Override
    public int available() throws IOException {
        return (pending.length + wrappedstream.available()) / BytesperData;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void close() throws IOException {
        wrappedstream.close();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean markSupported() {
        return wrappedstream.markSupported();
    }

    /**
     * Always fails, because a stream cannot be cloned.
     *
     * @return nothing.
     * @throws CloneNotSupportedException always.
     */
    @Override
    protected Object clone() throws CloneNotSupportedException {
        throw new CloneNotSupportedException("A stream cannot be cloned");
    }

    /**
     * {@inheritDoc}
     *
     * @param readlimit the amount of characters, not of bytes.
     */
    @Override
    public void mark(int readlimit) {
        wrappedstream.mark((int) Math.min(Integer.MAX_VALUE, (readlimit + 1L) * BytesperData));
        markedStarted = started;
        markedPending = pending;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void reset() throws IOException {
        wrappedstream.reset();
        started = markedStarted;
        pending = markedPending;
    }

    /**
     * Reads one byte for each character.
     *
     * @return the amount of characters that were read, or -1 at the end of the
     * stream.
     */
    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        Objects.checkFromIndexSize(off, len, b.length);
        if (len == 0) {
            return 0;
        }
        byte Buffer[] = new byte[Math.min(len, MAX_CHARACTERS) * BytesperData];
        readByteOrderMark();
        int results = pending.length;
        System.arraycopy(pending, 0, Buffer, 0, results);
        pending = new byte[0];
        if (results == 0 || (results < Buffer.length && wrappedstream.available() > 0)) {
            results += Math.max(0, wrappedstream.read(Buffer, results, Buffer.length - results));
        }
        results += readRestOfCharacter(Buffer, results, results);
        int characters = 0;
        for (int index = isBigEndian ? BytesperData - 1 : 0; index < results; index += BytesperData) {
            b[off + characters++] = Buffer[index];
        }
        return characters == 0 ? -1 : characters;
    }

    /**
     * Reads the rest of a character, because the stream can stop in the middle
     * of one.
     */
    private int readRestOfCharacter(byte[] Buffer, int position, long bytesRead) throws IOException {
        int extra = (int) (bytesRead % BytesperData);
        return extra == 0 ? 0 : wrappedstream.readNBytes(Buffer, position, BytesperData - extra);
    }

    /**
     * Skips characters, not bytes.
     *
     * @return the amount of characters that were skipped.
     */
    @Override
    public long skip(long n) throws IOException {
        if (n <= 0) {
            return 0;
        }
        readByteOrderMark();
        if (pending.length > 0) {
            pending = new byte[0];
            return 1 + skip(n - 1);
        }
        long skipped = wrappedstream.skip(Math.min(n, Long.MAX_VALUE / BytesperData) * BytesperData);
        skipped += readRestOfCharacter(new byte[BytesperData], 0, skipped);
        return skipped / BytesperData;
    }
}
