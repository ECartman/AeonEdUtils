/*
 *
 * Copyright © 2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.edi.utils.web;

/**
 * Tells how a download ended.
 *
 * @see ProgressListener#finished(DownloadResult)
 * @author Eduardo Vindas
 */
public final class DownloadResult {

    /**
     * The ways that a download can end.
     */
    public enum Status {
        /**
         * All the data was read.
         */
        COMPLETED,
        /**
         * The data could not be read. {@link #getError()} has the reason.
         */
        FAILED,
        /**
         * The thread that called read was interrupted, for example because the
         * user cancelled the download.
         */
        CANCELLED
    }

    private final Status status;
    private Throwable error;

    /**
     * Creates the result without an error.
     */
    DownloadResult(Status status) {
        this.status = status;
    }

    /**
     * Tells how the download ended.
     *
     * @return the way that it ended.
     */
    public Status getStatus() {
        return status;
    }

    /**
     * Sets the reason of a failed download.
     */
    void setError(Throwable error) {
        this.error = error;
    }

    /**
     * Returns the reason why the download failed.
     *
     * @return the same error that read throws, or null if the status is not
     * {@link Status#FAILED}.
     */
    public Throwable getError() {
        return error;
    }
}
