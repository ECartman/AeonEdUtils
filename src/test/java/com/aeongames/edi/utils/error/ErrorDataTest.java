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

import org.junit.jupiter.api.Test;

class ErrorDataTest {

    private static final String DEFAULT = "Error during the execution";

    @Test
    void usesTheMessageOfTheErrorOrOfItsCause() {
        assertEquals("boom", new ErrorData(new RuntimeException("boom")).getErrorMessage());
        assertEquals("inner", new ErrorData(new RuntimeException(null, new Exception("inner"))).getErrorMessage());
    }

    @Test
    void usesADefaultMessageWhenThereIsNone() {
        for (var error : new Throwable[]{new RuntimeException(), new RuntimeException(null, new Exception())}) {
            assertEquals(DEFAULT, new ErrorData(error).getErrorMessage());
            assertEquals(DEFAULT, new ErrorData(" ", error).getErrorMessage());
            assertEquals(DEFAULT, new ErrorData("title", null, error).getErrorMessage());
        }
    }

    @Test
    void keepsTheProvidedMessage() {
        assertEquals("mine", new ErrorData("mine", new RuntimeException("boom")).getErrorMessage());
    }

    @Test
    @SuppressWarnings("deprecation")
    void theOldNameOfTheTitleStillWorks() {
        var error = new ErrorData("title", null, new RuntimeException());
        assertEquals("title", error.getErrorTitle());
        assertEquals("title", error.getErrorTittle());
        assertEquals(DEFAULT, new ErrorData(" ", null, new RuntimeException()).getErrorTitle());
    }

    @Test
    void printsTheCauseOnce() {
        String stack = new ErrorData(new RuntimeException("outer", new Exception("inner"))).getErrorStack();
        assertEquals(2, stack.split("java.lang.Exception: inner", -1).length);
    }
}
