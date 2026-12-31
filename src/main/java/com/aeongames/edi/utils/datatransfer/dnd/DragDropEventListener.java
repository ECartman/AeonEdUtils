/* 
 *  Copyright © 2025-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.datatransfer.dnd;

import java.awt.Component;

/**
 * Listens to the drags and the drops over a component, for example to change
 * how the window looks.
 *
 * @see DragAndDropHelper#registerEventListener(DragDropEventListener)
 * @author Eduardo Vindas
 */
public interface DragDropEventListener {
    /**
     * Called when a drag enters the component. It runs in the thread of the
     * window (EDT), so it must return quickly. If it takes too long, the drag
     * and drop of the system can fail. The helper already accepted the drag, so
     * there is no need to do it here.
     *
     * @param AffectedDnDComponent the component that receives the drag.
     * @see java.awt.dnd.DropTargetListener#dragEnter(java.awt.dnd.DropTargetDragEvent)
     */
    public void dragEvent(Component AffectedDnDComponent);

    /**
     * Called when a drag leaves the component. It runs in the thread of the
     * window (EDT), so it must return quickly. If it takes too long, the drag
     * and drop of the system can fail.
     *
     * @param AffectedDnDComponent the component that receives the drag.
     * @see java.awt.dnd.DropTargetListener#dragExit(java.awt.dnd.DropTargetEvent)
     */
    public void dragExitEvent(Component AffectedDnDComponent);

    /**
     * Called when a drop ended, also if nobody could handle the data. It runs
     * in the thread of the window (EDT), so it must return quickly. If it takes
     * too long, the drag and drop of the system can fail.
     *
     * @param AffectedDnDComponent the component that receives the drag.
     * @see java.awt.dnd.DropTargetListener#drop(java.awt.dnd.DropTargetDropEvent)
     */
    public void dropCompleteEvent(Component AffectedDnDComponent);
}
