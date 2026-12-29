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
package com.aeongames.edi.utils.datatransfer.clipboard;

import static org.junit.jupiter.api.Assertions.*;

import com.aeongames.edi.utils.datatransfer.DataTransferException;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * uses a private clipboard, the clipboard of the system is not changed.
 */
class ClipboardServiceTest {

    private final Clipboard clipboard = new Clipboard("test");
    private final BlockingQueue<String> received = new LinkedBlockingQueue<>();
    private ClipboardService service = new ClipboardService(clipboard);

    @AfterEach
    void stop() {
        service.StopClipBoardService();
    }

    private static Transferable content(String text, DataFlavor... flavors) {
        return new Transferable() {
            @Override
            public DataFlavor[] getTransferDataFlavors() {
                return flavors;
            }

            @Override
            public boolean isDataFlavorSupported(DataFlavor flavor) {
                return java.util.List.of(flavors).contains(flavor);
            }

            @Override
            public Object getTransferData(DataFlavor flavor) {
                return text;
            }
        };
    }

    private void startReceivingText() {
        service.addFlavorHandler((flavor, stop, data) -> {
            try {
                return received.add((String) data.getTransferData(flavor));
            } catch (UnsupportedFlavorException | java.io.IOException ex) {
                throw new DataTransferException(ex);
            }
        }, DataFlavor.stringFlavor);
        assertTrue(service.StartClipBoardService());
    }

    private void assertReceived(String text) throws InterruptedException {
        assertEquals(text, received.poll(3, TimeUnit.SECONDS));
    }

    private void waitUntilIdle() throws InterruptedException {
        Thread.sleep(100);
        for (int i = 0; service.isProcessingTask(); i++) {
            assertTrue(i < 500, "the service is still processing");
            Thread.sleep(5);
        }
    }

    @Test
    void doesNotMissTheChangeAfterTakingTheOwnership() throws Exception {
        startReceivingText();
        clipboard.setContents(new StringSelection("first"), null);
        assertReceived("first");
        waitUntilIdle();
        clipboard.setContents(content("second", DataFlavor.stringFlavor, DataFlavor.imageFlavor), null);
        assertReceived("second");
        waitUntilIdle();
        clipboard.setContents(content("third", DataFlavor.stringFlavor), null);
        assertReceived("third");
    }

    @Test
    void doesNotMissTheFirstChangeAfterARestart() throws Exception {
        startReceivingText();
        clipboard.setContents(new StringSelection("first"), null);
        assertReceived("first");
        waitUntilIdle();
        assertTrue(service.StopClipBoardService());
        waitUntilTheThreadEnds();
        assertTrue(service.StartClipBoardService());
        clipboard.setContents(content("second", DataFlavor.stringFlavor, DataFlavor.imageFlavor), service);
        assertReceived("second");
    }

    private void waitUntilTheThreadEnds() throws InterruptedException {
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (service.isServiceThreadRunning()) {
            assertTrue(System.nanoTime() < limit, "the thread of the service did not end");
            Thread.sleep(0, 100_000);
        }
    }

    @Test
    void canStopAtAnyMoment() throws Exception {
        startReceivingText();
        for (int i = 0; i < 1500; i++) {
            if (i > 0) {
                assertTrue(service.StartClipBoardService());
            }
            for (long end = System.nanoTime() + i * 200L; System.nanoTime() < end;) {
                Thread.onSpinWait();
            }
            assertTrue(service.StopClipBoardService());
            waitUntilTheThreadEnds();
        }
    }

    @Test
    void continuesAfterAnUnexpectedError() throws Exception {
        var failures = new AtomicInteger();
        var broken = new Clipboard("broken") {
            @Override
            public synchronized Transferable getContents(Object requestor) {
                if (requestor instanceof ClipboardService && failures.getAndIncrement() == 0) {
                    throw new IllegalArgumentException("expected by the test");
                }
                return super.getContents(requestor);
            }
        };
        service = new ClipboardService(broken);
        startReceivingText();
        broken.setContents(new StringSelection("first"), null);
        for (int i = 0; i < 300 && failures.get() == 0; i++) {
            Thread.sleep(10);
        }
        waitUntilIdle();
        broken.setContents(content("second", DataFlavor.stringFlavor, DataFlavor.imageFlavor), null);
        assertReceived("second");
    }

    @Test
    void retriesAfterAnErrorButNotAfterAStop() throws Exception {
        var calls = new AtomicInteger();
        service.addFlavorHandler((flavor, stop, data) -> {
            if (calls.incrementAndGet() == 2) {
                assertTrue(service.StopClipBoardProcessing());
                assertTrue(stop.isStopSignalReceived());
            }
            throw new DataTransferException(null, "expected by the test");
        }, DataFlavor.stringFlavor);
        assertTrue(service.StartClipBoardService());
        clipboard.setContents(new StringSelection("first"), null);
        Thread.sleep(1000);
        assertEquals(2, calls.get());
    }
}
