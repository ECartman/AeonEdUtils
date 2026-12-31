/* 
 *  Copyright © 2012,2025-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.threading;

/**
 * Makes threads wait until another thread gives the signal. Call {@link
 * #StartWaitSignal()} first: without it, {@link #waitForSignal()} does not
 * wait.
 *
 * @author Eduardo Vindas
 */
public class SignalWaiter {

    /**
     * True while the threads must wait.
     */
    private volatile boolean await = false;

    /**
     * Creates a waiter that does not wait yet.
     */
    public SignalWaiter() {
    }

    /**
     * Waits until {@link #Signal()} is called. An interruption does not end the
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

    /**
     * From now on, {@link #waitForSignal()} waits for the next signal.
     *
     * @return always true.
     */
    public synchronized boolean StartWaitSignal() {
        if (!await) {
            await = true;
        }
        return await;
    }

    /**
     * Gives the signal. All the threads that are waiting continue.
     */
    public synchronized void Signal() {
        await = false;
        notifyAll();
    }
}
