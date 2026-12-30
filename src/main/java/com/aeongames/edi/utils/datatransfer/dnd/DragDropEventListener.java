/* 
 *  Copyright © 2025 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.datatransfer.dnd;

import java.awt.Component;

/**
 *
 * @author Eduardo Vindas
 */
public interface DragDropEventListener {
    /**
     * triggered by the Event Dispatch thread when a
     * {@link DropTargetListener#dragEnter(java.awt.dnd.DropTargetDragEvent)}
     * event happens. this method is ensured to be called by the EDT. note this
     * method will block the thread that trigger the Drag and Drop (if that
     * thread is NOT the EDT) and activity takes too long can cause problems on
     * the OS Drag And Drop functionality. thus make sure this method returns as
     * fast as possible. also note. the even is unfiltered. Accepting or
     * rejecting the Event is not required to be performed as this parent class
     * accept the event.
     *
     * @param AffecteDnDComponent the Component where the DnD event is affecting
     */
    public void dragEvent(Component AffecteDnDComponent);

    /**
     * triggered by the Event Dispatch thread when a
     * {@link DropTargetListener#dragExit(java.awt.dnd.DropTargetEvent)} event
     * happens. this method is ensured to be called by the EDT. note this method
     * will block the thread that trigger the Drag and Drop (if that thread is
     * NOT the EDT) and activity takes too long can cause problems on the OS
     * Drag And Drop functionality. thus make sure this method returns as fast
     * as possible. also note. the even is unfiltered.
     *
     * @param AffecteDnDComponent the Component where the DnD event is affecting
     */
    public void dragExitEvent(Component AffecteDnDComponent);

    /**
     * a method to be implemented by child classes. we ensure that the parameter
     * is not null, but not that the list is not empty. we however do NOT
     * warrantee that the Paths exists or that are valid thus the implementer
     * need to check whenever or not the path exist, can be read and such.
     * <strong>we do not warrantee this will be called from EDT</strong>
     *
     * @param fileList a NON-null list that contains the paths desired to be
     * loaded.
     */
    
    /**
     * triggered by the Event Dispatch thread when a
     * {@link DropTargetListener#drop(java.awt.dnd.DropTargetDropEvent)} event
     * concludes its execution and the Drop is consumed. this method is ensured
     * to be called by the EDT. note this method will block the thread that
     * trigger the Drag and Drop (if that thread is NOT the EDT) and activity
     * takes too long can cause problems on the OS Drag And Drop functionality.
     * thus make sure this method returns as fast as possible. also note. the
     * even is unfiltered.
     *
     * @param AffecteDnDComponent the Component where the DnD event is affecting
     */
    public void dropCompleteEvent(Component AffecteDnDComponent);
}
