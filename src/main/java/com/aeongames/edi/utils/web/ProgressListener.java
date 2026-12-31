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
 * Gets the progress of a download, and how it ended.
 *
 * @see LinkReader#read(java.net.URL, ProgressListener)
 * @author Eduardo Vindas
 */
public interface ProgressListener {

    /**
     * Called after each part of the data. The download waits until this method
     * returns, so it must be quick. It runs in the thread of the download, not
     * in the one that called read, and not in the thread of the window.
     *
     * @param downloaded the bytes that were already read.
     * @param total the size of the data in bytes, or -1 if it is not known.
     */
    void progress(long downloaded, long total);

    /**
     * Called only once, and there is no progress after it. It runs in the
     * thread that called read, before read returns or throws.
     *
     * @param result tells if the data is complete, or why it is not.
     */
    void finished(DownloadResult result);
}
