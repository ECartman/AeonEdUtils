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
