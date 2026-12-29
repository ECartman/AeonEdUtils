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
package com.aeongames.edi.utils.error;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ErrorDataTest {

    private static final String DEFAULT = "Error during Execution";

    @Test
    void usesTheMessageOfTheErrorOrOfItsCause() {
        assertEquals("boom", new ErrorData(new RuntimeException("boom")).getErrorMessage());
        assertEquals("inner", new ErrorData(new RuntimeException(null, new Exception("inner"))).getErrorMessage());
    }

    @Test
    void usesADefaultMessageWhenThereIsNone() {
        for (var error : new Throwable[]{new RuntimeException(), new RuntimeException(null, new Exception())}) {
            assertEquals(DEFAULT, new ErrorData(error).getErrorMessage());
            assertEquals(DEFAULT, new ErrorData(" ", error).getErrorMessage());
            assertEquals(DEFAULT, new ErrorData("title", null, error).getErrorMessage());
        }
    }

    @Test
    void keepsTheProvidedMessage() {
        assertEquals("mine", new ErrorData("mine", new RuntimeException("boom")).getErrorMessage());
    }

    @Test
    void printsTheCauseOnce() {
        String stack = new ErrorData(new RuntimeException("outer", new Exception("inner"))).getErrorStack();
        assertEquals(2, stack.split("java.lang.Exception: inner", -1).length);
    }
}
