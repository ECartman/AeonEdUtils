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

import java.nio.charset.Charset;
import org.junit.jupiter.api.Test;

class CharsetCompatibilityCheckerTest {

    @Test
    void acceptsAllTheUnicodeCharsets() {
        for (String name : new String[]{"UTF-8", "UTF-16", "UTF-16LE", "UTF-16BE", "UTF-32", "UTF-32LE", "UTF-32BE",
            "x-UTF-16LE-BOM", "X-UTF-32LE-BOM", "X-UTF-32BE-BOM"}) {
            assertTrue(CharsetCompatibilityChecker.charsetCompatibleWithBase64(Charset.forName(name)), name);
        }
        assertFalse(CharsetCompatibilityChecker.charsetCompatibleWithBase64(Charset.forName("IBM037")));
    }

    @Test
    void acceptsEveryInstalledCharset() {
        for (var charset : Charset.availableCharsets().values()) {
            assertDoesNotThrow(() -> CharsetCompatibilityChecker.isAsciiByteCompatible(charset), charset.name());
            assertDoesNotThrow(() -> CharsetCompatibilityChecker.charsetCompatibleWithBase64(charset), charset.name());
        }
        assertTrue(CharsetCompatibilityChecker.isAsciiByteCompatible(Charset.forName("UTF-8")));
        assertFalse(CharsetCompatibilityChecker.isAsciiByteCompatible(Charset.forName("UTF-16")));
    }
}
