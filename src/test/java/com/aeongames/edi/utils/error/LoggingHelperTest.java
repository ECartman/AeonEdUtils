/* 
 *  Copyright © 2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.error;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.logging.FileHandler;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class LoggingHelperTest {

    private static long files(Logger logger) {
        return Arrays.stream(logger.getHandlers()).filter(FileHandler.class::isInstance).count();
    }

    @Test
    void manyThreadsGetTheSameLoggerWithOneFile() throws InterruptedException {
        for (int round = 0; round < 10; round++) {
            String name = "threads" + round;
            var start = new CountDownLatch(1);
            var threads = new Thread[8];
            for (int i = 0; i < threads.length; i++) {
                threads[i] = new Thread(() -> {
                    try {
                        start.await();
                        LoggingHelper.getLogger(name);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                });
                threads[i].start();
            }
            start.countDown();
            for (var thread : threads) {
                thread.join();
            }
            assertEquals(1, files(LoggingHelper.getLogger(name)));
        }
    }

    @Test
    void anyNameHasAFile() {
        for (String name : new String[]{"a/b", "a\\b", "50%g", "what?", "a:b*"}) {
            assertEquals(1, files(LoggingHelper.getLogger(name)), name);
        }
    }

    @Test
    void usesTheNameOfTheCaller() {
        assertEquals(LoggingHelperTest.class.getName(), LoggingHelper.getClassLoggerForMe().getName());
    }
}
