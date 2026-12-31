/* 
 *  Copyright © 2025-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.datatransfer;

import java.util.EventListener;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import com.aeongames.edi.utils.threading.StopSignalProvider;

/**
 * The code that handles the data of the clipboard or of a drop.
 *
 * @author Eduardo Vindas C
 */
@FunctionalInterface
public interface FlavorProcessor extends EventListener {

    /**
     * Handles the data. {@link FlavorHandler} calls it only if the data has
     * this type, and no parameter is null.
     * <p>
     * If it needs a long time, it must check stopProvider from time to time,
     * and return if it has to stop.
     *
     * @param flavor the type of data to read.
     * @param transferData the data.
     * @param stopProvider tells if this function must stop and return.
     * @return true if the data was handled. If it is false, the next handler is
     * called.
     * @throws DataTransferException if the data cannot be read, for example
     * because another program is using it.
     */
    public boolean handleFlavor(DataFlavor flavor, StopSignalProvider stopProvider, Transferable transferData) throws DataTransferException;
}
