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

import java.nio.charset.Charset;
import org.junit.jupiter.api.Test;

class CharsetCompatibilityCheckerTest {

    @Test
    void acceptsAllTheUnicodeCharsets() {
        for (String name : new String[]{"UTF-8", "UTF-16", "UTF-16LE", "UTF-16BE", "UTF-32", "UTF-32LE", "UTF-32BE",
            "x-UTF-16LE-BOM", "X-UTF-32LE-BOM", "X-UTF-32BE-BOM"}) {
            assertTrue(CharsetCompatibilityChecker.charsetCompatibleWithBase64(Charset.forName(name)), name);
        }
        assertFalse(CharsetCompatibilityChecker.charsetCompatibleWithBase64(Charset.forName("IBM037")));
    }

    @Test
    void acceptsEveryInstalledCharset() {
        for (var charset : Charset.availableCharsets().values()) {
            assertDoesNotThrow(() -> CharsetCompatibilityChecker.isAsciiByteCompatible(charset), charset.name());
            assertDoesNotThrow(() -> CharsetCompatibilityChecker.charsetCompatibleWithBase64(charset), charset.name());
        }
        assertTrue(CharsetCompatibilityChecker.isAsciiByteCompatible(Charset.forName("UTF-8")));
        assertFalse(CharsetCompatibilityChecker.isAsciiByteCompatible(Charset.forName("UTF-16")));
    }
}
