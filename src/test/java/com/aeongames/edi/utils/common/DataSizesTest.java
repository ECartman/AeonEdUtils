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

import org.junit.jupiter.api.Test;

class DataSizesTest {

    @Test
    void eachSizeIsBiggerThanTheNext() {
        var sizes = DataSizes.values();
        assertEquals(1, DataSizes.bytee.size());
        assertEquals("KB", DataSizes.Kilobyte.getSuffix());
        for (int i = 0; i < sizes.length - 1; i++) {
            assertEquals(1024, sizes[i].size() / sizes[i + 1].size());
            assertEquals(1000, sizes[i].getNumericSize() / sizes[i + 1].getNumericSize());
        }
    }
}
