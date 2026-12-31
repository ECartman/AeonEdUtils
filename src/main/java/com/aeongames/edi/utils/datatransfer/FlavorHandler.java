/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.datatransfer;

import java.util.Set;
import java.util.Arrays;
import java.util.Objects;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.logging.Level;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import com.aeongames.edi.utils.error.LoggingHelper;
import com.aeongames.edi.utils.threading.StopSignalProvider;

/**
 * Joins a {@link FlavorProcessor} with the types of data (flavors) that it
 * accepts. It checks that the data has one of them before it calls the
 * processor.
 *
 * @author Eduardo Vindas
 * @version 1.5
 */
public class FlavorHandler {

    //<editor-fold defaultstate="collapsed" desc="Properties">
    private static final String LOGGERNAME = "DataTransferLogger";
    /**
     * The types of data that the processor accepts, in order of preference.
     */
    private final Set<DataFlavor> flavors;

    /**
     * Handles the data.
     */
    private final FlavorProcessor processor;

    /**
     * Tells the processor if it must stop.
     */
    private final StopSignalProvider stopProvider;
    //</editor-fold>

    /**
     * Creates the handler.
     *
     * @param stopper tells the processor if it must stop. If it is null, the
     * processor is never asked to stop.
     * @param processor handles the data.
     * @param flavors the types of data that the processor accepts, at least
     * one. The first ones are preferred.
     * @throws IllegalStateException if there are no flavors, or if the first
     * one is null.
     */
    public FlavorHandler(StopSignalProvider stopper, FlavorProcessor processor, DataFlavor... flavors) {
        flavors = Objects.requireNonNull(flavors, "The flavors cannot be null");
        if (flavors.length < 1 || flavors[0] == null) {
            throw new IllegalStateException("The first flavor cannot be null");
        }
        this.flavors = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(flavors)));
        stopProvider = Objects.requireNonNullElse(stopper, () -> false);//null means that it never stops
        this.processor = Objects.requireNonNull(processor, "The processor cannot be null");
    }

    /**
     * Calls the processor if it accepts the data.
     *
     * @param transferData the data to handle.
     * @return true if the data was handled. False if it is null, if the
     * processor does not accept it, or if the processor returns false.
     * @throws DataTransferException if the data cannot be read, for example
     * because another program is using it.
     */
    public final boolean handleFlavor(Transferable transferData) throws DataTransferException {
        if (Objects.isNull(transferData)) {
            return false;
        }
        var flavorToHandle = consumesAny(transferData.getTransferDataFlavors());
        if (Objects.isNull(flavorToHandle)) {
            return false;
        }
        LoggingHelper.getLogger(LOGGERNAME).log(Level.INFO, "Compatible handler found, calling: {0}", processor.getClass().getName());
        return processor.handleFlavor(flavorToHandle, stopProvider, transferData);
    }

    /**
     * Finds the type of data that this handler prefers.
     *
     * @param otherFlavor the types that are available.
     * @return the first type of this handler that is available, or null if
     * there is none.
     */
    public final DataFlavor consumesAny(DataFlavor... otherFlavor) {
        if (otherFlavor == null) {
            return null;
        }
        var list = Arrays.asList(otherFlavor);
        var encounter = flavors.stream().filter((t) -> t != null && list.contains(t)).findFirst();
        if(encounter.isPresent()){
            return encounter.get();
        }
        return null;
    }

    /**
     * Checks if this handler accepts any of these types of data.
     *
     * @param otherFlavor the types that are available.
     * @return true if it accepts at least one.
     */
    public final boolean canConsume(DataFlavor... otherFlavor) {
        return Objects.nonNull(consumesAny(otherFlavor));
    }

    /**
     * Returns the types of data that this handler accepts.
     *
     * @return the types, in order of preference. The set cannot be changed.
     */
    public final Set<DataFlavor> getFlavor() {
        return flavors;
    }
}
