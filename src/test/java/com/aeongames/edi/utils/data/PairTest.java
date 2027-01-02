/* 
 *  Copyright © 2026-2027 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.data;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PairTest {

    @Test
    void equalValuesAreEqualPairs() {
        assertEquals(new Pair<>("a", 1), new Pair<>("a", 1));
        assertEquals(new Pair<>("a", 1).hashCode(), new Pair<>("a", 1).hashCode());
        assertNotEquals(new Pair<>("a", "b"), new Pair<>("b", "a"));
    }

    @Test
    void theValuesCanBeNull() {
        assertEquals(new Pair<>(null, null), new Pair<>(null, null));
        assertEquals(new Pair<>("a", null).hashCode(), new Pair<>("a", null).hashCode());
    }
}
