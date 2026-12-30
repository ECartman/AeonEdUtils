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
 * gets the progress of a download, and how it ended.
 * <p>
 * at the end, only one of {@link #finished}, {@link #failed} and
 * {@link #cancelled} is called, and only once. there is no progress after it.
 * these three run in the thread that called read, before read returns or throws.
 * you only need to write the ones that you use.
 *
 * @see LinkReader#read(java.net.URL, ProgressListener)
 * @author Eduardo Vindas
 */
@FunctionalInterface
public interface ProgressListener {

    /**
     * the download waits until this method returns. so it must be quick. it
     * runs in the thread of the download, not in the one that called read, and
     * not in the thread of the window.
     *
     * @param downloaded the bytes that were already read
     * @param total the size of the data in bytes, or -1 if it is not known
     */
    void progress(long downloaded, long total);

    /**
     * all the data was read.
     *
     * @param size the size of the data in bytes
     */
    default void finished(long size) {
    }

    /**
     * the data could not be read.
     *
     * @param error the same error that read throws
     */
    default void failed(Throwable error) {
    }

    /**
     * the thread that called read was interrupted, for example because the user
     * cancelled the download.
     */
    default void cancelled() {
    }
}
