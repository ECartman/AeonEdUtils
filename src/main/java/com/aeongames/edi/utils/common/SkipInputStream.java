/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba. All rights reserved.
 *  
 *  THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 *  IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 *  FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 *  AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 *  LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 *  OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 *  THE SOFTWARE.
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
 * a class that defines a Input stream that skip a certain amount of bytes when
 * reading from it. this is useful so for example we read data that is formatted
 * in UTF 16 or UTF 32 and we want to read them AS IF it were ANSI or UTF-8.
 * thus we "skip" part of the bytes from the stream
 *
 * @author Eduardo Vindas
 */
public class SkipInputStream extends InputStream {

    /**
     * the most characters to read at once.
     */
    private static final int MAX_CHARACTERS = 16 * 1024;
    /**
     * the character set to assume we will be working with.
     */
    private final transient Charset DataCharset;
    /**
     * order of bytes
     */
    private transient boolean isbigEdian;
    /**
     * bytes per character
     */
    private final transient int BytesperData;
    /**
     * the underline stream to handle.
     */
    private final InputStream wrappedstream;
    /**
     * if the start of the stream was already checked for a byte order mark.
     */
    private boolean started = false;
    /**
     * the first character, if it was read while looking for the byte order mark.
     */
    private byte[] pending = {};
    private boolean markedStarted = false;
    private byte[] markedPending = pending;

    /**
     * a static function that can be called to Wrap on several other input streams
     * specifically.  
     * (MessageDigestStream(base64Decoder(SkipInputStream(toWrap))))
     * 
     * @param toWrap the stream to wrap
     * @param charEncoding the encoding to use for the SkipInputStream
     * @param diggester the digester algorith to use to wrap the SkipInputStream to calculate the digested signature
     * @return DigestInputStream that wraps a base64Stream that wraps the SkipInputStream that wraps the toWrap stream
     */
    public static final DigestInputStream getWrappedStream(InputStream toWrap, Charset charEncoding, MessageDigest diggester) {
        var base64Decoded = Base64.getDecoder()
                .wrap(new SkipInputStream(toWrap, charEncoding));
        //diggester.reset();//the caller need to ensure this 
        DigestInputStream digestStream = new DigestInputStream(base64Decoded, diggester);
        //digestStream.on(true);//the caller need to ensure this 
        return digestStream;
    }

    public SkipInputStream(InputStream IS, Charset charset) {
        wrappedstream = IS;
        // the average size is wrong for charsets where only some characters use more bytes
        BytesperData = "AA".getBytes(charset).length - "A".getBytes(charset).length;
        DataCharset = charset;
        isbigEdian = CharsetCompatibilityChecker.RemoveBOM(DataCharset, String.valueOf('A').getBytes(charset));
    }

    /**
     * the byte order mark is not part of the text, and it gives the real order.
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
            isbigEdian = true;
        } else if (Arrays.equals(first, ByteUtils.reverse(mark))) {
            isbigEdian = false;
        } else {
            pending = first;
        }
    }

    @Override
    public int read() throws IOException {
        var data = new byte[1];
        return read(data, 0, 1) == -1 ? -1 : data[0] & 0xFF;
    }

    @Override
    public int available() throws IOException {
        return (pending.length + wrappedstream.available()) / BytesperData;
    }

    @Override
    public void close() throws IOException {
        wrappedstream.close();
    }

    @Override
    public boolean markSupported() {
        return wrappedstream.markSupported();
    }

    /**
     * fails due this class is not to be cloned.
     *
     * @return nothing
     * @throws CloneNotSupportedException always as this class is not allowed to
     * be cloned.
     */
    @Override
    protected Object clone() throws CloneNotSupportedException {
        throw new CloneNotSupportedException("not allowed");
    }

    @Override
    public void mark(int readlimit) {
        wrappedstream.mark((int) Math.min(Integer.MAX_VALUE, (readlimit + 1L) * BytesperData));
        markedStarted = started;
        markedPending = pending;
    }

    @Override
    public void reset() throws IOException {
        wrappedstream.reset();
        started = markedStarted;
        pending = markedPending;
    }

    /**
     * reads one byte for each character.
     *
     * @return the amount of characters read, or -1 at the end of the stream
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
        for (int index = isbigEdian ? BytesperData - 1 : 0; index < results; index += BytesperData) {
            b[off + characters++] = Buffer[index];
        }
        return characters == 0 ? -1 : characters;
    }

    /**
     * the wrapped stream can stop in the middle of a character.
     */
    private int readRestOfCharacter(byte[] Buffer, int position, long bytesRead) throws IOException {
        int extra = (int) (bytesRead % BytesperData);
        return extra == 0 ? 0 : wrappedstream.readNBytes(Buffer, position, BytesperData - extra);
    }

    /**
     * skips characters, not bytes.
     *
     * @return the amount of characters skipped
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
