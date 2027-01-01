/* 
 *  Copyright © 2025-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */

/**
 * Shared classes for desktop applications: clipboard, drag and drop, logs,
 * links, errors, bytes, texts, settings and threads.
 */
module com.aeongames.edi.utils {
    requires java.base;
    requires transitive java.desktop;
    requires transitive java.datatransfer;
    requires transitive java.logging;
    requires transitive java.management;
    exports com.aeongames.edi.utils.datatransfer.clipboard;
    exports com.aeongames.edi.utils.datatransfer.dnd;
    exports com.aeongames.edi.utils.datatransfer;
    exports com.aeongames.edi.utils.error;
    exports com.aeongames.edi.utils.threading;
    exports com.aeongames.edi.utils.common;
    exports com.aeongames.edi.utils.web;
    exports com.aeongames.edi.utils.data;
    exports com.aeongames.edi.utils.file;
    exports com.aeongames.edi.utils.text;
}
