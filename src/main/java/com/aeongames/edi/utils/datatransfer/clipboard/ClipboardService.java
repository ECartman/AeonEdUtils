/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.datatransfer.clipboard;

import java.awt.Toolkit;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Objects;
import java.util.LinkedHashSet;
import java.util.logging.Level;
import javax.swing.SwingUtilities;
import java.awt.HeadlessException;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.FlavorEvent;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.FlavorListener;
import java.awt.datatransfer.ClipboardOwner;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import com.aeongames.edi.utils.error.LoggingHelper;
import com.aeongames.edi.utils.datatransfer.FlavorHandler;
import com.aeongames.edi.utils.datatransfer.FlavorProcessor;
import com.aeongames.edi.utils.datatransfer.DataTransferException;

/**
 * Watches a clipboard, and gives its data to your code when it changes.
 * <p>
 * Add one or more {@link FlavorProcessor} before you start the service, with
 * {@link #addFlavorHandler(FlavorProcessor, DataFlavor...)} or {@link
 * #addPriorityFlavorHandler(FlavorProcessor, DataFlavor...)}. When the
 * clipboard changes, the service calls the first one that accepts the data. If
 * it returns true, the other ones are not called.
 * <p>
 * The processors run in the thread of the service, not in the thread of the
 * window (EDT), so the window does not stop while they work. So there can be a
 * short delay after the change.
 *
 * <p><strong>Large data</strong></p>
 * <ul>
 * <li>The clipboard has <a
 * href="https://devblogs.microsoft.com/oldnewthing/20220608-00/?p=106727">no
 * maximum size</a>. If the data can be large, read it as a stream, and stop
 * when it is enough.</li>
 * <li>Java can already copy the data when the {@link Transferable} is created,
 * before you ask for it.</li>
 * <li>Java converts the text to a String and then to the type that you ask for,
 * also if it is a stream of bytes. This needs time and memory, and the String
 * stays in memory for some time. Remember it if the text is confidential.</li>
 * </ul>
 *
 * <p>How the clipboard of Windows works:
 * <a
 * href="https://learn.microsoft.com/en-us/windows/win32/dataxchg/clipboard">Clipboard</a>
 * and
 * <a
 * href="https://learn.microsoft.com/en-us/windows/win32/dataxchg/using-the-clipboard">Using
 * the clipboard</a>.</p>
 *
 * @see FlavorListener
 * @see FlavorProcessor
 * @since 1.2
 * @author Eduardo Vindas
 */
public final class ClipboardService implements Runnable, FlavorListener, ClipboardOwner {

    //<editor-fold defaultstate="collapsed" desc="Statics">
    /**
     * The name of the logger of this class.
     */
    private static final String LOGGERNAME = "DataTransferLogger";
    /**
     * How many times it tries again if the clipboard cannot be read.
     */
    private static final byte MAX_CONTENTRETRY = 3;

    /**
     * The milliseconds to wait before it tries again.
     */
    private static final int MILLIS_ERROR_DELAY = 150;

    /**
     * The clipboard of the system, or null if there is no screen.
     */
    private static final Clipboard SYSTEM_CLIPBOARD;

    static {
        Clipboard tmp = null;
        try {
            tmp = Toolkit.getDefaultToolkit().getSystemClipboard();
        } catch (HeadlessException e) {
            //There is no screen.
        }
        SYSTEM_CLIPBOARD = tmp;
    }

    /**
     * The only service of the system clipboard. It is created when somebody
     * asks for it.
     */
    private static ClipboardService Singleton_Instance = null;
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Globals">
    /**
     * The thread of the service. Each start creates a new one.
     */
    private volatile Thread backerThread = null;
    /**
     * The clipboard that this service watches.
     */
    private final Clipboard ServiceClipboard;
    /**
     * True from the start of the service until somebody asks it to stop. The
     * thread can still be running for a moment after that, see {@link
     * #isServiceThreadRunning()}.
     */
    private volatile boolean serviceOnline = false;

    /**
     * True while the data of a change is processed. If it changes to false
     * before the end, the processor must stop. The processors check it with
     * {@link com.aeongames.edi.utils.threading.StopSignalProvider}.
     *
     * @see #StopClipBoardProcessing()
     */
    private volatile boolean processingData = false;

    /**
     * True to process the clipboard also if it did not change. TODO: nobody
     * sets it to true. Remove it, or add a function that does it.
     */
    private volatile boolean forceProcess = false;

    /**
     * The changes that are waiting for the thread of the service.
     */
    private ArrayBlockingQueue<Clipboard> RequestQueue;

    /**
     * The handlers, in order of priority. If several of them accept the data,
     * the first one is called first.
     */
    private final LinkedHashSet<FlavorHandler> FlavorsListPriority;
    /**
     * The handler of each processor, to find it when the processor is removed.
     */
    private final HashMap<FlavorProcessor, FlavorHandler> MapProcessors;

    /**
     * True if this service is the owner of the clipboard.
     */
    private final AtomicBoolean Owner = new AtomicBoolean(false);

    /**
     * True to ignore the next change, because this service made it when it
     * became the owner of the clipboard.
     */
    private final AtomicBoolean SkipNext = new AtomicBoolean(false);

    /**
     * Stops the service when the program ends.
     */
    private final ShutdownListener Myshutdownlistener;
    //</editor-fold>

    /**
     * Returns the service of the system clipboard. The first call creates it,
     * but does not start it.
     *
     * @return the service. It is always the same one.
     * @throws HeadlessException if there is no screen.
     * @see #StartClipBoardService()
     */
    public static final synchronized ClipboardService getClipboardService() {
        if (Objects.isNull(Singleton_Instance)) {
            Singleton_Instance = new ClipboardService();
        }
        return Singleton_Instance;
    }

    /**
     * Creates the service of the system clipboard.
     *
     * @throws HeadlessException if there is no screen.
     */
    private ClipboardService() {
        this(SYSTEM_CLIPBOARD);
    }

    /**
     * Creates the service of a clipboard. It does not watch it until the
     * service starts.
     *
     * @param clipboard the clipboard to watch.
     * @throws HeadlessException if the clipboard is null.
     */
    ClipboardService(Clipboard clipboard) {
        if (clipboard == null) {
            LoggingHelper.getLogger(LOGGERNAME).log(Level.SEVERE, "There is no clipboard, because there is no screen");
            throw new HeadlessException("There is no clipboard available");
        }
        //5 is enough, because the changes of the same clipboard are joined. If it is
        //full, the oldest one is removed.
        ServiceClipboard = clipboard;
        RequestQueue = new ArrayBlockingQueue<>(5);
        FlavorsListPriority = new LinkedHashSet<>();
        MapProcessors = new HashMap<>();
        Myshutdownlistener = new ShutdownListener(this);
    }

    /**
     * Prepares the service for a new start.
     */
    private synchronized void resetValues() {
        processingData = false;
        forceProcess = false;
        if (!Myshutdownlistener.CanEngage()) {
            Myshutdownlistener.reset(this);
        }
        try {
            Runtime.getRuntime().addShutdownHook(Myshutdownlistener);
        } catch (Throwable err) {
            LoggingHelper.getLogger(LOGGERNAME).log(Level.SEVERE, "Unable to add the shutdown hook", err);
        }
        //a change that never arrived must not hide the first change of the new run
        SkipNext.set(false);
        RequestQueue.clear();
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
     * @throws IllegalStateException if the service is online or processing
     * data, if there are no flavors, or if the first one is null.
     */
    private synchronized void addFlavorHandler(FlavorProcessor handler, boolean priority, DataFlavor... flavors) {
        if (isServiceOnline() || isProcessingTask()) {
            throw new IllegalStateException(
                    "Cannot add a FlavorProcessor while the service is running or processing data.");
        }
        Objects.requireNonNull(handler, "The FlavorProcessor cannot be null");
        Objects.requireNonNull(flavors, "The flavors cannot be null");
        if (MapProcessors.containsKey(handler)) {
            return;
        }
        var itemHandler = new FlavorHandler(() -> {
            return !isProcessingTask();
        }, handler, flavors);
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
     * @throws IllegalStateException if the service is online or processing
     * data, if there are no flavors, or if the first one is null.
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
     * @throws IllegalStateException if the service is online or processing
     * data, if there are no flavors, or if the first one is null.
     */
    public final void addPriorityFlavorHandler(FlavorProcessor handler, DataFlavor... flavors) {
        addFlavorHandler(handler, true, flavors);
    }

    /**
     * Removes a processor from the list.
     *
     * @param handler the processor to remove.
     * @return true if it was in the list.
     * @throws IllegalStateException if the service is online or processing
     * data.
     */
    public synchronized boolean RemoveFlavorHandler(FlavorProcessor handler) {
        if (isServiceOnline() || isProcessingTask()) {
            throw new IllegalStateException(
                    "Cannot remove a FlavorProcessor while the service is running or processing data.");
        }
        LoggingHelper.getLogger(LOGGERNAME).log(Level.INFO, "Removing a FlavorProcessor");
        var tmp = MapProcessors.remove(handler);
        if (tmp != null) {
            return FlavorsListPriority.remove(tmp);
        }
        return false;
    }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Start/Stop Service">
    /**
     * Starts the service in a new thread.
     *
     * @return true if it started. False if it is already running, if the thread
     * of the last run did not end yet, or if there are no processors.
     */
    public synchronized boolean StartClipBoardService() {
        LoggingHelper.getLogger(LOGGERNAME).entering("ClipboardService", "StartClipBoardService()");
        if (serviceOnline) {
            return false;
        }
        if (FlavorsListPriority.isEmpty()) {
            return false;
        }
        //The thread of the last run can still be working.
        if (Objects.nonNull(backerThread)) {
            var notFinished = backerThread.isAlive() || backerThread.getState() != Thread.State.TERMINATED;
            if (notFinished) {
                return false;
            }
        }
        LoggingHelper.getLogger(LOGGERNAME).info("The service is going to start");
        resetValues();
        //It is online before the thread starts. So it can be stopped at once, and no
        //change of the clipboard is lost.
        LoggingHelper.getLogger(LOGGERNAME).info("Starting the thread of the service");
        serviceOnline = true;
        backerThread = new Thread(this, "ClipBoardListenerThread");
        ServiceClipboard.addFlavorListener(this);
        backerThread.setDaemon(true);
        backerThread.start();
        return true;
    }

    /**
     * Asks the service to stop. If it is processing data, it finishes that work
     * first. To stop that work too, call {@link #StopClipBoardProcessing()}.
     *
     * @return false if the service was not running.
     */
    public synchronized boolean StopClipBoardService() {
        if (!serviceOnline) {
            return false;
        }
        LoggingHelper.getLogger(LOGGERNAME).info("Asking the service to stop");
        serviceOnline = false;
        ServiceClipboard.removeFlavorListener(this);
        RequestQueue.clear();
        this.notifyAll();
        return true;
    }

    /**
     * Asks the processor that is working now to stop. The service continues,
     * and it processes the next change. To stop the service, call {@link
     * #StopClipBoardService()}.
     * <p>
     * The work does not stop at once: the processor must check the signal. For
     * example, it can still be waiting for the data of the clipboard.
     *
     * @return false if no data is being processed.
     */
    public synchronized boolean StopClipBoardProcessing() {
        if (!processingData) {
            return false;
        }
        LoggingHelper.getLogger(LOGGERNAME).info("Asking to stop the processing of the data");
        processingData = false;
        return true;
    }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Status methods">
    /**
     * Checks if the thread of the service is running. It can still be running
     * after the service was asked to stop. The answer can already be old when
     * you get it, because the service runs in another thread.
     *
     * @return true if the thread is running.
     * @see #isServiceOnline()
     */
    public boolean isServiceThreadRunning() {
        if (backerThread != null) {
            return backerThread.isAlive();
        }
        return false;
    }

    /**
     * Checks if the service was started, and nobody asked it to stop. It does
     * not tell if its thread is running. The answer can already be old when you
     * get it, because the service runs in another thread.
     *
     * @return true if the service is online.
     * @see #isServiceThreadRunning()
     */
    public boolean isServiceOnline() {
        return serviceOnline;
    }

    /**
     * Checks if the service is processing data. The answer can already be old
     * when you get it, because the service runs in another thread.
     *
     * @return true if it is processing data.
     * @see #isServiceOnline()
     */
    public boolean isProcessingTask() {
        return processingData;
    }
    //</editor-fold>

    /**
     * Processes the changes of the clipboard until the service stops. The
     * service calls it in its own thread, so do not call it directly.
     */
    @Override
    public void run() {
        LoggingHelper.getLogger(LOGGERNAME).info("The thread of the service started");
        byte retrypending = MAX_CONTENTRETRY;
        while (serviceOnline) {
            synchronized (this) {
                //the stop can happen before we get the lock, and nobody would wake us
                if (!serviceOnline) {
                    break;
                }
                LoggingHelper.getLogger(LOGGERNAME).info("Checking for work");
                if (RequestQueue.isEmpty() && !forceProcess) {
                    try {
                        LoggingHelper.getLogger(LOGGERNAME).info("Waiting for work");
                        this.wait();
                    } catch (InterruptedException e) {
                        LoggingHelper.getLogger(LOGGERNAME).log(Level.WARNING,
                                "The thread was interrupted", e);
                    }
                    //it can also wake up without work, so check again
                    continue;
                }
                forceProcess = false;
                processingData = true;
            }
            Clipboard clipboardToRetry = null;
            try {
                clipboardToRetry = processClipboardChange(getNextQueuedClip());
            } catch (RuntimeException ex) {
                LoggingHelper.getLogger(LOGGERNAME).log(Level.SEVERE, "Unexpected error, the service continues", ex);
            }
            if (Objects.nonNull(clipboardToRetry) && retrypending-- > 0) {
                LoggingHelper.getLogger(LOGGERNAME).info("There was an error. It will try again after a moment.");
                RequestQueue.offer(clipboardToRetry);
                //the owner of the clipboard can still be writing its data
                try {
                    Thread.sleep(MILLIS_ERROR_DELAY);
                } catch (InterruptedException ex) {
                }
            } else {
                retrypending = MAX_CONTENTRETRY;
            }
            synchronized (this) {
                processingData = false;
            }
        }
        LoggingHelper.getLogger(LOGGERNAME).info("The service ended");
        Myshutdownlistener.softDisengage();
        try {
            Runtime.getRuntime().removeShutdownHook(Myshutdownlistener);
        } catch (java.lang.IllegalStateException ISE) {
            //The program is already ending, so the hook cannot be removed.
        }
    }

    /**
     * Returns the next clipboard to process, and removes its repeated requests.
     * If there are no requests, it is the clipboard of this service.
     *
     * @return the clipboard to process.
     */
    private Clipboard getNextQueuedClip() {
        var clipboard = RequestQueue.poll();
        if (clipboard == null) {
            clipboard = ServiceClipboard;
        }
        while (!RequestQueue.isEmpty() && clipboard == RequestQueue.peek()) {
            RequestQueue.poll();
        }
        return clipboard;
    }

    /**
     * Opens the clipboard. If another program is using it, it waits and tries
     * again.
     *
     * @param clipboard the clipboard to read.
     * @return the data, or null if it cannot be read or if the processing was
     * asked to stop.
     */
    private Transferable getClipboardContent(Clipboard clipboard) {
        Transferable contents = null;
        boolean errorstate;//true if the clipboard could not be opened
        int pendingRetry = MAX_CONTENTRETRY;
        do {
            errorstate = false;
            try {
                contents = clipboard.getContents(this);
                if (Objects.isNull(contents) || !processingData) {
                    return null;
                }
            } catch (IllegalStateException ise) {
                LoggingHelper.getLogger(LOGGERNAME).log(Level.SEVERE,
                        "The clipboard is busy. Waiting to try again", ise);
                try {
                    Thread.sleep(MILLIS_ERROR_DELAY);
                } catch (InterruptedException ex) {
                }
                errorstate = true;
            }
        } while (errorstate && pendingRetry-- > 0);
        return contents;
    }

    /**
     * Gives the data of the clipboard to the handlers.
     *
     * @param clipboard the clipboard to read.
     * @return the clipboard if the data could not be read and it must try
     * again, or null if there is nothing else to do.
     */
    private Clipboard processClipboardChange(Clipboard clipboard) {
        LoggingHelper.getLogger(LOGGERNAME).info("The clipboard changed. Reading it");
        Transferable contents = getClipboardContent(clipboard);
        if (Objects.isNull(contents) || !processingData) {
            return null;
        }
        DebugLog(contents);
        for (FlavorHandler handler : FlavorsListPriority) {
            try {
                var result = handler.handleFlavor(contents);
                if (result) {
                    LoggingHelper.getLogger(LOGGERNAME).info("The data of the clipboard was handled");
                    break;
                }
            } catch (DataTransferException Cex) {
                LoggingHelper.getLogger(LOGGERNAME)
                        .log(Level.SEVERE, "The data of the clipboard could not be read", Cex);
                //do not try again if we were asked to stop
                return processingData ? clipboard : null;
            } catch (Throwable ex) {
                //An error of a handler must not stop the other ones.
                LoggingHelper.getLogger(LOGGERNAME)
                        .log(Level.SEVERE, "Error in the handler of the clipboard", ex);
            }
            if (!processingData) {
                return null;
            }
        }
        if (!Owner.get()) {
            if (!processingData) {
                return null;
            }
            regainOwnership(contents);
        }
        return null;
    }

    /**
     * Writes the types of data to the log, only in debug mode.
     */
    private void DebugLog(Transferable contents) {
        if (!LoggingHelper.RunningInDebugMode()) {
            return;
        }
        HashSet<String> flavorsNames = new HashSet<>();
        HashSet<String> flavorsMime = new HashSet<>();
        for (DataFlavor flavor : contents.getTransferDataFlavors()) {
            if (flavor == null) {
                continue;
            }
            var added = flavorsNames.add(flavor.getHumanPresentableName());
            var added2 = flavorsMime.add(flavor.getDefaultRepresentationClassAsString());
            if (added) {
                if (added2) {
                    LoggingHelper.getLogger(LOGGERNAME+".debug").log(Level.INFO, "Flavor: {0} :: Flavor Class: {1}", new Object[]{flavor.getHumanPresentableName(), flavor.getDefaultRepresentationClassAsString()});
                } else {
                    LoggingHelper.getLogger(LOGGERNAME+".debug").log(Level.INFO, "Flavor: {0}", new Object[]{flavor.getHumanPresentableName()});
                }
            } else if (added2) {
                LoggingHelper.getLogger(LOGGERNAME+".debug").log(Level.INFO, "Flavor Class: {0}", new Object[]{flavor.getDefaultRepresentationClassAsString()});
            }
        }
        flavorsNames.clear();
        flavorsMime.clear();
    }

    /**
     * {@inheritDoc}
     * <p>
     * It adds the change to the queue, and wakes the thread of the service.
     *
     * @param e the change.
     * @throws NoSuchMethodError if it is not called from the thread of the
     * window (EDT). Java always calls it from there.
     */
    @Override
    public void flavorsChanged(FlavorEvent e) {
        //TODO: tell a listener that the clipboard changed.
        if (SwingUtilities.isEventDispatchThread()) {
            synchronized (ClipboardService.this) {
                if (SkipNext.get()) {
                    SkipNext.set(false);
                    return;
                }
                if (serviceOnline) {
                    if (e.getSource() instanceof Clipboard clipboard) {
                        if (RequestQueue.isEmpty() || !clipboard.equals(RequestQueue.peek())) {
                            var added = RequestQueue.offer(clipboard);
                            if (!added) {
                                LoggingHelper.getLogger(LOGGERNAME).warning("The queue is full. The oldest change is removed and will not be processed.");
                                RequestQueue.poll();
                                RequestQueue.offer(clipboard);
                            }
                        }
                    } else if (RequestQueue.isEmpty() || !ServiceClipboard.equals(RequestQueue.peek())) {
                        RequestQueue.offer(ServiceClipboard);
                    }
                    if (!processingData) {
                        ClipboardService.this.notifyAll();
                    }
                }
            }
        } else {
            throw new NoSuchMethodError("This function must be called from the EDT.");
        }

    }

    /**
     * {@inheritDoc}
     * <p>
     * It happens when another program, or other code of this one, writes to the
     * clipboard.
     */
    @Override
    public void lostOwnership(Clipboard clipboard, Transferable contents) {
        LoggingHelper.getLogger(LOGGERNAME).log(Level.INFO, "This service is not the owner of the clipboard anymore");
        Owner.set(false);
        //the next change is from someone else, even if our own never triggered the listener
        SkipNext.set(false);
    }

    /**
     * Becomes the owner of the clipboard again, by writing the same data to it.
     * Java needs this to notice the next change.
     * <p>
     * It is slow with a lot of data (about 40 MB or more), because Java copies
     * and converts all of it. A better way needs native code, for example with
     * JNA.
     *
     * @param t the data that is now in the clipboard.
     */
    private void regainOwnership(Transferable t) {
        try {
            SkipNext.set(true);
            //An idea to make it faster: offer only the types that are streams, so Java
            //does not convert the text to all the other types. It is not used now.
            /*
            final var underlyingTransferable = t;
            // Create a custom Transferable for byte[] data
            t = new Transferable() {
                private final LinkedHashSet<DataFlavor> StreamFlavored = new LinkedHashSet<>();

                @SuppressWarnings("deprecation")
                private void populateFlavors() {
                    if (StreamFlavored.isEmpty()) {
                        //first the type that is native to the system
                        if (underlyingTransferable.isDataFlavorSupported(DataFlavor.getTextPlainUnicodeFlavor())) {
                            StreamFlavored.add(DataFlavor.getTextPlainUnicodeFlavor());
                        }
                        //add the rest
                        for (DataFlavor transferDataFlavor : underlyingTransferable.getTransferDataFlavors()) {
                            if (transferDataFlavor.isRepresentationClassInputStream()
                                    //plainTextFlavor is very slow
                                    && !transferDataFlavor.equals(DataFlavor.plainTextFlavor)) {
                                StreamFlavored.add(transferDataFlavor);
                            }
                        }
                    }
                }

                @Override
                public DataFlavor[] getTransferDataFlavors() {
                    populateFlavors();
                    return StreamFlavored.toArray(DataFlavor[]::new);
                }

                @Override
                public boolean isDataFlavorSupported(DataFlavor flavor) {
                    populateFlavors();
                    return StreamFlavored.contains(flavor);
                }

                @Override
                public Object getTransferData(DataFlavor flavor) throws IOException, UnsupportedFlavorException {
                    if (!isDataFlavorSupported(flavor)) {
                        throw new UnsupportedFlavorException(flavor);
                    }
                    return underlyingTransferable.getTransferData(flavor);
                }
            };
            //there are no streams, so use the original data
            if (t.getTransferDataFlavors().length == 0) {
                t = underlyingTransferable;
            }
             */
            //before the call, as we could lose the ownership again while it runs
            Owner.set(true);
            ServiceClipboard.setContents(t, this);
        } catch (Throwable e) {
            Owner.set(false);
            SkipNext.set(false);
            LoggingHelper.getLogger(LOGGERNAME).log(Level.WARNING, "Unable to become the owner of the clipboard", e);
        }
    }

    /**
     * Stops the service when the program ends.
     */
    private class ShutdownListener extends Thread {

        /**
         * The service to stop, or null if there is nothing to stop.
         */
        ClipboardService attachedListener;

        private ShutdownListener(ClipboardService theListener) {
            Objects.requireNonNull(theListener);
            attachedListener = theListener;
        }

        /**
         * Prepares it for a new start of the service.
         */
        private synchronized void reset(ClipboardService theListener) {
            Objects.requireNonNull(theListener);
            attachedListener = theListener;
        }

        /**
         * Checks if there is a service to stop.
         */
        private synchronized boolean CanEngage() {
            return Objects.nonNull(attachedListener);
        }

        /**
         * Stops the service, only the first time that it is called.
         *
         * @return false if there was nothing to stop.
         */
        private boolean StopTheService() {
            ClipboardService service;
            synchronized (this) {
                service = attachedListener;
                attachedListener = null;
            }
            if (Objects.isNull(service)) {
                return false;
            }
            //without our lock: starting the service takes both locks in the other order
            if (service.isServiceThreadRunning()) {
                service.StopClipBoardProcessing();
                service.StopClipBoardService();
            }
            return true;
        }

        /**
         * Forgets the service, because it already ended.
         *
         * @return always false.
         */
        private synchronized boolean softDisengage() {
            if (Objects.isNull(attachedListener)) {
                return false;
            }
            if (!attachedListener.isServiceThreadRunning() || !attachedListener.isServiceOnline()) {
                attachedListener = null;
            }
            return false;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void run() {
            StopTheService();
        }

    }
}
