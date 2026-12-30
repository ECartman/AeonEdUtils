/* 
 *  Copyright © 2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.threading;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class SignalWaiterTest {

    @Test
    void theSignalWakesAllTheThreadsAndKeepsTheInterruption() throws InterruptedException {
        var waiter = new SignalWaiter();
        waiter.StartWaitSignal();
        var finished = new AtomicInteger();
        var interrupted = new AtomicInteger();
        var threads = new ArrayList<Thread>();
        for (int i = 0; i < 3; i++) {
            var thread = new Thread(() -> {
                waiter.waitForSignal();
                if (Thread.currentThread().isInterrupted()) {
                    interrupted.incrementAndGet();
                }
                finished.incrementAndGet();
            });
            thread.setDaemon(true);
            thread.start();
            threads.add(thread);
        }
        for (var thread : threads) {
            while (thread.getState() != Thread.State.WAITING) {
                Thread.sleep(5);
            }
        }
        threads.get(0).interrupt();
        threads.get(0).join(200);
        assertEquals(0, finished.get(), "only the signal ends the wait");
        waiter.Signal();
        for (var thread : threads) {
            thread.join(2000);
        }
        assertEquals(3, finished.get());
        assertEquals(1, interrupted.get());
    }
}
