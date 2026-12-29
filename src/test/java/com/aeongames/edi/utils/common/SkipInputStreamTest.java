/* 
 *  Copyright © 2026 Eduardo Vindas Cordoba. All rights reserved.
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

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SkipInputStreamTest {

    private static final String TEXT = "The quick brown fox";

    private static SkipInputStream open(String text, String charset) {
        var encoding = Charset.forName(charset);
        return new SkipInputStream(new ByteArrayInputStream(text.getBytes(encoding)), encoding);
    }

    private static String ascii(byte[] data) {
        return new String(data, StandardCharsets.US_ASCII);
    }

    @ParameterizedTest
    @ValueSource(strings = {"UTF-8", "UTF-16LE", "UTF-16BE", "UTF-32LE", "UTF-32BE"})
    void readsOneByteForEachCharacter(String charset) throws IOException {
        assertEquals(TEXT, ascii(open(TEXT, charset).readAllBytes()));
        var one = open("ab", charset);
        assertEquals('a', one.read());
        assertEquals('b', one.read());
        assertEquals(-1, one.read());
        var buffer = new byte[10];
        var in = open("abc", charset);
        assertEquals(3, in.available());
        assertEquals(0, in.read(buffer, 0, 0));
        assertEquals(3, in.read(buffer, 2, 8));
        assertEquals("abc", ascii(buffer).substring(2, 5));
        assertEquals(-1, in.read(buffer));
    }

    @ParameterizedTest
    @ValueSource(strings = {"UTF-8", "UTF-16LE", "UTF-16BE", "UTF-32LE", "UTF-32BE"})
    void skipsAndReturnsToTheMark(String charset) throws IOException {
        var in = open(TEXT, charset);
        in.mark(100);
        assertEquals(4, in.skip(4));
        assertEquals('q', in.read());
        assertEquals(TEXT.length() - 5, in.skip(1000));
        in.reset();
        assertEquals('T', in.read());
    }

    @ParameterizedTest
    @ValueSource(strings = {"UTF-16LE", "UTF-16BE", "UTF-32LE", "UTF-32BE"})
    void readsStreamsThatGiveFewBytesEachTime(String charset) throws IOException {
        var encoding = Charset.forName(charset);
        InputStream slow = new ByteArrayInputStream(TEXT.getBytes(encoding)) {
            @Override
            public synchronized int read(byte[] b, int off, int len) {
                return super.read(b, off, Math.min(len, 3));
            }

            @Override
            public synchronized long skip(long n) {
                return super.skip(Math.min(n, 1));
            }
        };
        var in = new SkipInputStream(slow, encoding);
        assertEquals('T', in.read());
        assertEquals("he quick brown fox", ascii(in.readAllBytes()));
    }

    @Test
    void decodesBase64AndCalculatesTheDigest() throws Exception {
        byte[] data = TEXT.repeat(1000).getBytes(StandardCharsets.UTF_8);
        var source = new ByteArrayInputStream(Base64.getEncoder().encodeToString(data).getBytes(StandardCharsets.UTF_16LE));
        try (var in = SkipInputStream.getWrappedStream(source, StandardCharsets.UTF_16LE, MessageDigest.getInstance("SHA-256"))) {
            assertArrayEquals(data, in.readAllBytes());
            assertArrayEquals(MessageDigest.getInstance("SHA-256").digest(data), in.getMessageDigest().digest());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"UTF-16", "x-UTF-16LE-BOM", "X-UTF-32LE-BOM", "X-UTF-32BE-BOM"})
    void doesNotReturnTheByteOrderMark(String charset) throws IOException {
        for (String declared : new String[]{charset, charset.contains("32") ? "UTF-32" : "UTF-16"}) {
            var data = TEXT.getBytes(Charset.forName(charset));
            var in = new SkipInputStream(new ByteArrayInputStream(data), Charset.forName(declared));
            in.mark(100);
            assertEquals('T', in.read());
            in.reset();
            assertEquals(4, in.skip(4));
            assertEquals(TEXT.substring(4), ascii(in.readAllBytes()));
        }
    }

    @Test
    void readsAllTheCharsetsCompatibleWithBase64() throws IOException {
        String text = "ABCxyz0189+/-_=";
        for (var charset : Charset.availableCharsets().values()) {
            if (CharsetCompatibilityChecker.charsetCompatibleWithBase64(charset)) {
                assertEquals(text, ascii(open(text, charset.name()).readAllBytes()), charset.name());
            }
        }
    }
}
