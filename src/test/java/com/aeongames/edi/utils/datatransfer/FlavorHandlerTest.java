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
package com.aeongames.edi.utils.datatransfer;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import org.junit.jupiter.api.Test;

class FlavorHandlerTest {

    private final FlavorHandler handler = new FlavorHandler(null, (flavor, stop, data) -> !stop.isStopSignalReceived(),
            DataFlavor.stringFlavor, null);

    @Test
    void acceptsMissingFlavors() {
        assertFalse(handler.canConsume((DataFlavor[]) null));
        assertFalse(handler.canConsume());
        assertFalse(handler.canConsume(null, DataFlavor.imageFlavor));
        assertEquals(DataFlavor.stringFlavor, handler.consumesAny(null, DataFlavor.stringFlavor));
    }

    @Test
    void callsTheProcessor() throws DataTransferException {
        assertTrue(handler.handleFlavor(new StringSelection("text")));
        assertFalse(handler.handleFlavor(null));
    }
}
