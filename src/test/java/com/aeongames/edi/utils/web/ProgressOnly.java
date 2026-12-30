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

import java.util.function.BiConsumer;

/**
 * a listener for the tests that do not check how the download ended.
 */
record ProgressOnly(BiConsumer<Long, Long> action) implements ProgressListener {

    @Override
    public void progress(long downloaded, long total) {
        action.accept(downloaded, total);
    }

    @Override
    public void finished(DownloadResult result) {
    }
}
