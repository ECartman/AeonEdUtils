/* 
 *  Copyright © 2025-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.datatransfer;

/**
 * The data of the clipboard or of a drop could not be read, for example because
 * another program was using it. {@link
 * com.aeongames.edi.utils.datatransfer.clipboard.ClipboardService} waits a
 * moment and tries again.
 *
 * @author Eduardo Vindas
 * @see java.lang.Exception
 * @since 1.0
 */
public final class DataTransferException extends Exception {

    /**
     * Creates the exception without a message.
     *
     * @param Source the error that caused this one, or null.
     */
    public DataTransferException(Exception Source) {
        super(Source);
    }

    /**
     * Creates the exception with a message.
     *
     * @param Source the error that caused this one, or null.
     * @param msg the message.
     */
    public DataTransferException(Exception Source, String msg) {
        super(msg, Source);
    }

    /**
     * Returns the exception that caused this one.
     *
     * @return the cause, or null if there is none, or if it is an {@link
     * Error}.
     * @see Exception#getCause()
     */
    public Exception getUnderlyingException() {
        if (getCause() instanceof Exception ex) {
            return ex;
        }
        return null;
    }

    /**
     * Returns the exception that caused this one.
     *
     * @return the cause, or null.
     * @deprecated the name has a mistake. Use {@link
     * #getUnderlyingException()}.
     */
    @Deprecated(since = "1.13")
    public Exception getUnderlineEx() {
        return getUnderlyingException();
    }
}
