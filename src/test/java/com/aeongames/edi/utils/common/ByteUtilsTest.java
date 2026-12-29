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

import java.nio.ByteBuffer;
import org.junit.jupiter.api.Test;

class ByteUtilsTest {

    @Test
    void buffersAreReadyToRead() {
        assertEquals(1, ByteUtils.toByteBuff(true).get());
        assertEquals(0, ByteUtils.toByteBuff(false).get());
        assertEquals(7, ByteUtils.toByteBuff((byte) 7).get());
        assertEquals(-5, ByteUtils.toByteBuff((short) -5).getShort());
        assertEquals('x', ByteUtils.toByteBuff('x').getChar());
        assertEquals(5, ByteUtils.toByteBuff(5).getInt());
        assertEquals(5L, ByteUtils.toByteBuff(5L).getLong());
        assertEquals(1.5f, ByteUtils.toByteBuff(1.5f).getFloat());
        assertEquals(1.5d, ByteUtils.toByteBuff(1.5d).getDouble());
        assertEquals(ByteBuffer.wrap(new byte[]{1, 2}), ByteUtils.toByteBuff(new byte[]{1, 2}));
        assertEquals(ByteBuffer.wrap(new byte[]{1, 2}), ByteUtils.toSafeByteBuff(new byte[]{1, 2}));
    }

    @Test
    void convertsToHexadecimalAndBack() {
        byte[] data = {0, 1, 127, -128, -1};
        assertEquals("00017f80ff", ByteUtils.byteArrayToString(data));
        assertEquals("00017f80ff", ByteUtils.byteArrayToString(ByteUtils.toByteBuff(data)));
        assertArrayEquals(data, ByteUtils.hexToBytes("00017f80ff"));
        assertArrayEquals(new byte[]{3, 2, 1}, ByteUtils.reverse(new byte[]{1, 2, 3}));
    }

    @Test
    void rejectsIncompleteHexadecimal() {
        for (String wrong : new String[]{"abc", "+1", "xy"}) {
            assertThrows(NumberFormatException.class, () -> ByteUtils.hexToBytes(wrong), wrong);
        }
        assertEquals(0, ByteUtils.hexToBytes("").length);
    }
}
