/* 
 *  Copyright © 2025 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.threading;

/**
 * a functional interface to check of the current execution should halt and the 
 * function that is checking should return as soon as possible. 
 * @author Eduardo Vindas
 */
@FunctionalInterface
public interface StopSignalProvider {
    /**
     * This method should be called to check if a stop signal has been received.
     * a function that uses this interface should check for the stop signal 
     * at any point in the code where it is safe to stop the process.
     * specially for any point before and after a blocking call.
     * @return true if a stop signal has been received, false otherwise.
     */
    public boolean isStopSignalReceived();

}
