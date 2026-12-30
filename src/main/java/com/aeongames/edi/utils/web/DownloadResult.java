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
 * how a download ended.
 *
 * @see ProgressListener#finished(DownloadResult)
 * @author Eduardo Vindas
 */
public final class DownloadResult {

    /**
     * the ways that a download can end.
     */
    public enum Status {
        /**
         * all the data was read.
         */
        COMPLETED,
        /**
         * the data could not be read. {@link #getError()} has the reason.
         */
        FAILED,
        /**
         * the thread that called read was interrupted, for example because the
         * user cancelled the download.
         */
        CANCELLED
    }

    private final Status status;
    private Throwable error;

    DownloadResult(Status status) {
        this.status = status;
    }

    public Status getStatus() {
        return status;
    }

    void setError(Throwable error) {
        this.error = error;
    }

    /**
     * @return the same error that read throws, or null if the status is not
     * {@link Status#FAILED}
     */
    public Throwable getError() {
        return error;
    }
}
