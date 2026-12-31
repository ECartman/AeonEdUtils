/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.datatransfer.dnd;

import java.util.List;
import java.util.HashMap;
import java.util.Objects;
import java.awt.Component;
import java.util.LinkedList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.logging.Level;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DnDConstants;
import javax.swing.SwingUtilities;
import java.awt.dnd.DropTargetEvent;
import java.awt.dnd.DropTargetListener;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.InvalidDnDOperationException;
import java.util.concurrent.CopyOnWriteArraySet;
import com.aeongames.edi.utils.error.LoggingHelper;
import com.aeongames.edi.utils.datatransfer.FlavorHandler;
import com.aeongames.edi.utils.datatransfer.FlavorProcessor;
import com.aeongames.edi.utils.datatransfer.DataTransferException;

/**
 * Receives the data that the user drops on one or more components, and gives it
 * to the handlers.
 *
 * @author Eduardo Vindas
 * @version 1.7
 */
public class DragAndDropHelper implements DropTargetListener {

    //<editor-fold defaultstate="collapsed" desc="Properties">
    /**
     * The name of the logger of this class.
     */
    private static final String LOGGERNAME = "DataTransferLogger";
    /**
     * The components that receive drops.
     */
    protected final LinkedList<DropTarget> Targets;
    /**
     * The types of data to ignore. A drag that has only these types is
     * rejected.
     */
    protected final LinkedHashSet<DataFlavor> FlavorsIgnore;
    /**
     * The handlers, in order of priority. If several of them accept the data,
     * the first one is called first.
     */
    private final LinkedHashSet<FlavorHandler> FlavorsListPriority;
    /**
     * The listeners of the drags and the drops. A listener can remove itself
     * while it is being called.
     */
    private final CopyOnWriteArraySet<DragDropEventListener> dndListeners;
    /**
     * The handler of each processor, to find it when the processor is removed.
     */
    private final HashMap<FlavorProcessor, FlavorHandler> MapProcessors;

    //</editor-fold>
    /**
     * Creates a helper without components and without handlers.
     *
     * @param ignoreFlavors the types of data to ignore. It can be empty.
     */
    public DragAndDropHelper(DataFlavor... ignoreFlavors) {
        Targets = new LinkedList<>();
        dndListeners = new CopyOnWriteArraySet<>();
        FlavorsIgnore = new LinkedHashSet<>();
        FlavorsListPriority = new LinkedHashSet<>();
        MapProcessors = new HashMap<>();
        if (ignoreFlavors != null && ignoreFlavors.length > 0) {
            Collections.addAll(FlavorsIgnore, ignoreFlavors);
        }
    }

    //<editor-fold defaultstate="collapsed" desc="Add/Remove Handlers">
    /**
     * Adds a processor at the start or at the end of the list. If the same
     * processor was already added, nothing changes.
     *
     * @param handler the processor to add.
     * @param priority true to add it at the start, so it is called first.
     * @param flavors the types of data that the processor accepts, at least
     * one.
     * @throws IllegalStateException if there are no flavors, or if the first
     * one is null.
     */
    private synchronized void addFlavorHandler(FlavorProcessor handler, boolean priority, DataFlavor... flavors) {
        Objects.requireNonNull(handler, "The FlavorProcessor cannot be null");
        Objects.requireNonNull(flavors, "The flavors cannot be null");
        if (MapProcessors.containsKey(handler)) {
            return;
        }
        //null, because a drop is never asked to stop.
        var itemHandler = new FlavorHandler(null, handler, flavors);
        MapProcessors.put(handler, itemHandler);
        LoggingHelper.getLogger(LOGGERNAME).log(Level.INFO, "Adding a FlavorProcessor");
        if (priority) {
            FlavorsListPriority.addFirst(itemHandler);
        } else {
            FlavorsListPriority.addLast(itemHandler);
        }
    }

    /**
     * Adds a processor at the end of the list, so the other ones are called
     * first. If the same processor was already added, nothing changes.
     *
     * @param handler the processor to add.
     * @param flavors the types of data that the processor accepts, at least
     * one.
     * @throws IllegalStateException if there are no flavors, or if the first
     * one is null.
     */
    public final void addFlavorHandler(FlavorProcessor handler, DataFlavor... flavors) {
        addFlavorHandler(handler, false, flavors);
    }

    /**
     * Adds a processor at the start of the list, so it is called first. If the
     * same processor was already added, nothing changes.
     *
     * @param handler the processor to add.
     * @param flavors the types of data that the processor accepts, at least
     * one.
     * @throws IllegalStateException if there are no flavors, or if the first
     * one is null.
     */
    public final void addPriorityFlavorHandler(FlavorProcessor handler, DataFlavor... flavors) {
        addFlavorHandler(handler, true, flavors);
    }

    /**
     * Removes a processor from the list. A drop that is being processed can
     * still call it.
     *
     * @param handler the processor to remove.
     * @return true if it was in the list.
     */
    public synchronized boolean RemoveFlavorHandler(FlavorProcessor handler) {
        LoggingHelper.getLogger(LOGGERNAME).log(Level.INFO, "Removing a FlavorProcessor");
        var tmp = MapProcessors.remove(handler);
        if (tmp != null) {
            return FlavorsListPriority.remove(tmp);
        }
        return false;
    }
    //</editor-fold>

    /**
     * Returns a copy, so the handlers can change while a drop is processed.
     */
    private synchronized List<FlavorHandler> getHandlers() {
        return List.copyOf(FlavorsListPriority);
    }

    //<editor-fold defaultstate="collapsed" desc="Target Registration">
    /**
     * Starts to receive the drops of a component.
     *
     * @param UIComponent the component.
     * @return false if it was already registered.
     */
    public synchronized boolean RegisterTarget(final Component UIComponent) {
        var matches = Targets.stream().filter((target) -> {
            return Objects.equals(target.getComponent(), UIComponent);
        }).count();
        if (matches > 0) {
            return false;
        }
        var newdrop = new DropTarget(UIComponent, DnDConstants.ACTION_COPY_OR_MOVE, this);
        Targets.add(newdrop);
        return true;
    }

    /**
     * Stops receiving the drops of a component.
     *
     * @param UIComponent the component.
     * @return false if it was not registered.
     */
    public synchronized boolean unRegisterTarget(Component UIComponent) {
        var matches = Targets.stream().filter((target) -> {
            return Objects.equals(target.getComponent(), UIComponent);
        });
        boolean change = false;
        for (var target : matches.toList()) {
            target.removeDropTargetListener(this);
            target.removeNotify();
            target.setActive(false);
            change = Targets.remove(target) || change;
        }
        return change;
    }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Drag Events">    
    /**
     * {@inheritDoc}
     * <p>
     * It rejects the drag if all its types of data are ignored. If not, it
     * accepts it and tells the listeners.
     */
    @Override
    public final void dragEnter(DropTargetDragEvent dtde) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        if (ignoreFlavor(dtde)) {
            log.log(Level.INFO, "dragEnter is rejected");
            dtde.rejectDrag();
            return;
        }
        //the listeners update the window.
        triggerDragEvent(dtde.getDropTargetContext().getComponent());
        log.log(Level.INFO, "dragEnter at the location: {0}", dtde.getLocation());
        dtde.acceptDrag(DnDConstants.ACTION_COPY);
    }

    /**
     * {@inheritDoc}
     * <p>
     * It rejects the drag if all its types of data are ignored.
     */
    @Override
    public void dragOver(DropTargetDragEvent dtde) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        if (ignoreFlavor(dtde)) {
            log.log(Level.INFO, "dragOver is rejected");
            dtde.rejectDrag();
            return;
        }
        log.log(Level.FINE, "dragOver at the location: {0}", dtde.getLocation());
        dtde.acceptDrag(DnDConstants.ACTION_COPY);
    }

    /**
     * {@inheritDoc}
     * <p>
     * It rejects the drag if all its types of data are ignored.
     */
    @Override
    public void dropActionChanged(DropTargetDragEvent dtde) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        if (ignoreFlavor(dtde)) {
            log.log(Level.INFO, "dropActionChanged is rejected");
            dtde.rejectDrag();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * It tells the listeners.
     */
    @Override
    public final void dragExit(DropTargetEvent dte) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        log.log(Level.INFO, "dragExit at the component: {0}", dte.getDropTargetContext().getComponent().getClass().getName());
        triggerDragExitEvent(dte.getDropTargetContext().getComponent());
    }

    /**
     * Finds the first handler that accepts the drop.
     * <p>
     * Java does not allow reading the data before the drop is accepted. So this
     * checks only the types of data. The handler checks them again when it
     * reads the data. See the <a
     * href="https://docs.oracle.com/javase/1.5.0/docs/guide/dragndrop/spec/dnd1.html">specification
     * of drag and drop</a>.
     *
     * @return the handler, or null if nobody accepts the drop.
     */
    private FlavorHandler isDroppable(DropTargetDropEvent dtde) {
        var flavors = dtde.getCurrentDataFlavors();
        DebugLogFlavors(flavors);
        FlavorHandler detected = null;
        for (var flavorHandler : getHandlers()) {
            if (flavorHandler.canConsume(flavors)) {
                detected = flavorHandler;
                break;
            }
        }
        return detected;
    }
    /**
     * Writes the types of data to the log, only in debug mode.
     */
    private void DebugLogFlavors(DataFlavor flavors[]) {
        if (!LoggingHelper.RunningInDebugMode()) {
            return;
        }
        if (flavors == null || flavors.length == 0) {
            LoggingHelper.getLogger(LOGGERNAME+".debug").log(Level.INFO,"The source did not report any type of data.");
            return;
        }
        HashMap<String,LinkedHashSet<String>> flavorsNames = new HashMap<>();
        for (DataFlavor flavor : flavors) {
            if (flavor == null) {
                continue;
            }
            var list= flavorsNames.get(flavor.getHumanPresentableName());
            if(list==null){
                list = new LinkedHashSet<>();
            }
            var added = list.add(flavor.getDefaultRepresentationClassAsString());
            flavorsNames.put(flavor.getHumanPresentableName(), list);
                    
            if (added) {
                LoggingHelper.getLogger(LOGGERNAME+".debug").log(Level.INFO, "Flavor: {0} :: Flavor Class: {1}\nMIME:{2}",
                        new Object[]{flavor.getHumanPresentableName(),
                            flavor.getDefaultRepresentationClassAsString(),
                        flavor.getMimeType()
                        });
            }
        }
        flavorsNames.clear();
    }

    /**
     * Writes the actions of the drop to the log.
     *
     * @param dropAction the actions that the source reported.
     */
    private void logDropActionType(int dropAction) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        StringBuilder Loginfo = new StringBuilder();
        if ((dropAction & DnDConstants.ACTION_LINK) != 0) {
            Loginfo.append("Contains \"ACTION_LINK\"");
            Loginfo.append(" ");
        }
        if ((dropAction & DnDConstants.ACTION_COPY) != 0) {
            Loginfo.append("Contains \"ACTION_COPY\"");
            Loginfo.append(" ");
        }
        if ((dropAction & DnDConstants.ACTION_MOVE) != 0) {
            Loginfo.append("Contains \"ACTION_MOVE\"");
            Loginfo.append(" ");
        }
        if (dropAction == DnDConstants.ACTION_NONE) {
            Loginfo.append("Contains \"ACTION_NONE\"");
        }
        log.log(Level.INFO, "The drop reports these actions: {0}",
                Loginfo.toString().strip());
    }

    /**
     * {@inheritDoc}
     * <p>
     * Java needs this order: {@link DropTargetDropEvent#acceptDrop(int)}, read
     * the data, and {@link DropTargetDropEvent#dropComplete(boolean)}. If
     * nobody accepts the data, it only calls {@link
     * DropTargetDropEvent#rejectDrop()}.
     */
    @Override
    public void drop(DropTargetDropEvent dtde) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        log.log(Level.INFO, "Drop at the location: {0}", dtde.getLocation());
        var detected = isDroppable(dtde);        
        logDropActionType(dtde.getDropAction());
        if (Objects.isNull(detected)) {
            //The source did not report any type of data, or nobody accepts it.
            dtde.rejectDrop();
            triggerDropComplete(dtde.getDropTargetContext().getComponent());
            return;
        }
        dtde.acceptDrop(dtde.getDropAction());
        Transferable contents = null;
        try {
            contents = dtde.getTransferable();
        } catch (InvalidDnDOperationException ex) {
            log.log(Level.SEVERE, "Unable to read the data of the drop", ex);
        }
        boolean handled = false;
        if (Objects.nonNull(contents)) {
            handled = processDrop(detected, contents);
        }
        dtde.dropComplete(handled);
        //the listeners update the window.
        triggerDropComplete(dtde.getDropTargetContext().getComponent());
    }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Process Drop Event">
    /**
     * Calls the handler that accepted the drop. If it does not handle the data,
     * it calls the other ones in order of priority.
     *
     * @param detected the handler to call first.
     * @param contents the data of the drop.
     * @return true if a handler handled the data.
     */
    private boolean processDrop(FlavorHandler detected, Transferable contents) {
        boolean bail = runDrop(detected, contents);
        if (bail) {
            return bail;
        }
        for (FlavorHandler handler : getHandlers()) {
            if (Objects.equals(handler, detected)) {
                continue;
            }
            bail = runDrop(handler, contents);
            if (bail) {
                break;
            }
        }
        return bail;
    }

    /**
     * Calls a handler, and writes its errors to the log.
     *
     * @param handler the handler to call.
     * @param contents the data of the drop.
     * @return true if it handled the data.
     */
    private boolean runDrop(FlavorHandler handler, Transferable contents) {
        try {
            var result = handler.handleFlavor(contents);
            if (result) {
                LoggingHelper.getLogger(LOGGERNAME).info("The data of the drop was handled");
                return true;
            }
        } catch (DataTransferException Cex) {
            LoggingHelper.getLogger(LOGGERNAME)
                    .log(Level.SEVERE, "The data of the drop could not be read", Cex);
        } catch (Throwable ex) {
            //An error of a handler must not stop the other ones.
            LoggingHelper.getLogger(LOGGERNAME)
                    .log(Level.SEVERE, "Error in the handler of the drop", ex);
        }
        return false;
    }
    //</editor-fold>

    /**
     * Checks if a drag has only types of data to ignore.
     *
     * @param dtde the drag to check.
     * @return true if all its types are ignored. False if at least one is not,
     * or if the source does not report them.
     */
    private boolean ignoreFlavor(DropTargetDragEvent dtde) {
        if (dtde.getCurrentDataFlavors() == null
                || dtde.getCurrentDataFlavors().length == 0) {
            //Sometimes a browser does not report the types while it drags an image.
            return false;
        }
        for (var flavor : dtde.getCurrentDataFlavors()) {
            if (!FlavorsIgnore.contains(flavor)) {
                return false;
            }
        }
        return true;
    }

    //<editor-fold defaultstate="collapsed" desc="UI events">
    /**
     * Tells the listeners, in the thread of the window, that a drag entered.
     */
    private void triggerDragEvent(final Component component) {
        for (DragDropEventListener dndListener : dndListeners) {
            if (SwingUtilities.isEventDispatchThread()) {
                dndListener.dragEvent(component);
            } else {
                SwingUtilities.invokeLater(() -> {
                    dndListener.dragEvent(component);
                });
            }
        }
    }

    /**
     * Tells the listeners, in the thread of the window, that a drag left.
     */
    private void triggerDragExitEvent(final Component component) {
        for (DragDropEventListener dndListener : dndListeners) {
            if (SwingUtilities.isEventDispatchThread()) {
                dndListener.dragExitEvent(component);
            } else {
                SwingUtilities.invokeLater(() -> {
                    dndListener.dragExitEvent(component);
                });
            }
        }
    }

    /**
     * Tells the listeners, in the thread of the window, that a drop ended.
     */
    private void triggerDropComplete(Component component) {
        for (DragDropEventListener dndListener : dndListeners) {
            if (SwingUtilities.isEventDispatchThread()) {
                dndListener.dropCompleteEvent(component);
            } else {
                SwingUtilities.invokeLater(() -> {
                    dndListener.dropCompleteEvent(component);
                });
            }
        }
    }

    /**
     * Adds a listener of the drags and the drops.
     *
     * @param eventListener the listener.
     * @return false if it was already added.
     */
    public synchronized boolean registerEventListener(DragDropEventListener eventListener) {
        Objects.requireNonNull(eventListener, "The eventListener cannot be null");
        return dndListeners.add(eventListener);
    }

    /**
     * Removes a listener.
     *
     * @param eventListener the listener.
     * @return false if it was not in the list.
     */
    public synchronized boolean removeEventListener(DragDropEventListener eventListener) {
        Objects.requireNonNull(eventListener, "The eventListener cannot be null");
        return dndListeners.remove(eventListener);
    }
    //</editor-fold>

}
