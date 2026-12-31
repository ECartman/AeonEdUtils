/* 
 *  Copyright © 2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.datatransfer;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import org.junit.jupiter.api.Test;

class FlavorHandlerTest {

    private final FlavorHandler handler = new FlavorHandler(null, (flavor, stop, data) -> !stop.isStopSignalReceived(),
            DataFlavor.stringFlavor, null);

    @Test
    void acceptsMissingFlavors() {
        assertFalse(handler.canConsume((DataFlavor[]) null));
        assertFalse(handler.canConsume());
        assertFalse(handler.canConsume(null, DataFlavor.imageFlavor));
        assertEquals(DataFlavor.stringFlavor, handler.consumesAny(null, DataFlavor.stringFlavor));
    }

    @Test
    void callsTheProcessor() throws DataTransferException {
        assertTrue(handler.handleFlavor(new StringSelection("text")));
        assertFalse(handler.handleFlavor(null));
    }

    @Test
    @SuppressWarnings("deprecation")
    void theExceptionKeepsItsCause() {
        var cause = new java.io.IOException("busy");
        var error = new DataTransferException(cause);
        assertSame(cause, error.getUnderlyingException());
        assertSame(cause, error.getUnderlineEx());
        assertNull(new DataTransferException(null).getUnderlyingException());
    }
}
