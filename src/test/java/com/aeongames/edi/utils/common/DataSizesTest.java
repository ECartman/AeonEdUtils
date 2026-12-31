/* 
 *  Copyright © 2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.common;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DataSizesTest {

    @Test
    void eachSizeIsBiggerThanTheNext() {
        var sizes = DataSizes.values();
        assertEquals(1, DataSizes.Byte.size());
        assertEquals("KB", DataSizes.Kilobyte.getSuffix());
        for (int i = 0; i < sizes.length - 1; i++) {
            assertEquals(1024, sizes[i].size() / sizes[i + 1].size());
            assertEquals(1000, sizes[i].getNumericSize() / sizes[i + 1].getNumericSize());
        }
    }

    @Test
    @SuppressWarnings("deprecation")
    void theOldNameOfTheByteStillWorks() {
        assertSame(DataSizes.Byte, DataSizes.bytee);
    }
}
