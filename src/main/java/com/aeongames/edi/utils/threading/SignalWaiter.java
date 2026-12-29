/* 
 *  Copyright © 2012,2025-2026 Eduardo Vindas Cordoba. All rights reserved.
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
package com.aeongames.edi.utils.threading;

/**
 * simple await class example.
 * @author Eduardo Vindas 
 */
public class SignalWaiter {

    private volatile boolean await = false;

    public SignalWaiter() {
    }

    /**
     * waits until {@link #Signal()} is called. an interruption does not end the
     * wait, but the thread is still marked as interrupted when this returns.
     */
    public synchronized void waitForSignal() {
        boolean interrupted = false;
        while (await) {
            try {
                wait();
            } catch (InterruptedException e) {
                interrupted = true;
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    public synchronized boolean StartWaitSignal() {
        if (!await) {
            await = true;
        }
        return await;
    }

    public synchronized void Signal() {
        await = false;
        notifyAll();
    }
}
