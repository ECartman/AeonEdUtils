/* 
 *  Copyright © 2025-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.threading;

/**
 * Tells a task that it must stop. The task must check it from time to time, and
 * return as soon as possible.
 *
 * @author Eduardo Vindas
 */
@FunctionalInterface
public interface StopSignalProvider {
    /**
     * Checks if the task must stop. Call it at any point where it is safe to
     * stop, especially before and after a call that can take a long time.
     *
     * @return true if the task must stop.
     */
    public boolean isStopSignalReceived();

}
