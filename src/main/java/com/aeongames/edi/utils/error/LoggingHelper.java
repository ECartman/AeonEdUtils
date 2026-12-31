/*
 *
 * Copyright © 2016,2019,2024-2026 Eduardo Vindas Cordoba.
 * 
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.error;

import java.util.Map;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import java.util.HashMap;
import java.util.logging.Level;
import java.nio.file.LinkOption;
import java.util.logging.Logger;
import java.util.logging.FileHandler;
import java.util.logging.XMLFormatter;
import java.util.logging.SimpleFormatter;

/**
 * Creates loggers that also write to a file in the folder Logs.
 *
 * @see LoggingHelper#getLogger(java.lang.String)
 * @see LoggingHelper#getDefaultLogger()
 * @see LoggingHelper#getClassLoggerForMe()
 * @see LoggingHelper#RunningInDebugMode()
 * @author Eduardo Vindas
 */
public class LoggingHelper {

    //<editor-fold defaultstate="collapsed" desc="Constructor">
    /**
     * This class has only static functions, so there are no objects of it.
     *
     * @throws IllegalAccessException always.
     */
    private LoggingHelper() throws IllegalAccessException {
        throw new IllegalAccessException("This class cannot be instantiated");
    }
    //</editor-fold >

    //<editor-fold defaultstate="collapsed" desc="Constants">
    private static final String DEFAULT_LOGGER_NAME = "CenterLogger";
    /**
     * The default logger of the application. TODO: find a way to use the name
     * of the application or of the project.
     */
    private static final Logger DEFAULTLOGGER = Logger.getLogger(DEFAULT_LOGGER_NAME);
    /**
     * The end of the name of the log files. Java replaces %g with the number of
     * the file.
     */
    public static final String LOG_FILE_PATTERN = ".%g.log";
    /**
     * The maximum size of each file, in bytes: 512 MB.
     */
    public static final int FILE_SIZE_LIMIT = 1_073_741_824/2;
    /**
     * The maximum number of files of each logger. Then the oldest one is
     * replaced.
     */
    public static final int FILE_COUNT = 5;
    /**
     * The folder of the logs, inside the folder where the program runs.
     */
    private static final Path LOG_FOLDER = Path.of("Logs");

    /**
     * The loggers that were already requested. They must stay here: Java
     * discards the loggers that nobody uses, but their files stay open.
     */
    private static final Map<String, Logger> RegisteredLoggers = new HashMap<>();
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="variables">
    /**
     * True if the folder of the logs already exists.
     */
    private static boolean FolderChecked = false;

    /**
     * True to write the files as simple text (the default), false to write them
     * as XML. It is used only for the loggers that are created after the
     * change.
     */
    public static boolean SimpleFormatter = true;
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Static initialization">
    static {
        ensureErrorFolderExists();
        try {
            //The default handlers of Java, like the console, are not changed.
            DEFAULTLOGGER.addHandler(getDefaultFileHandler(DEFAULT_LOGGER_NAME));
            DEFAULTLOGGER.setLevel(Level.ALL);
            RegisteredLoggers.put(DEFAULT_LOGGER_NAME, DEFAULTLOGGER);
        } catch (IOException | SecurityException ex1) {
            Logger.getLogger(LoggingHelper.class.getName()).log(Level.SEVERE, null, ex1);
        }
    }
    //</editor-fold>

    /**
     * Returns the logger with this name. The first time, it adds a file to the
     * logger, and sets its level to {@link Level#ALL}. You can change the level
     * after that.
     *
     * @param LogID the name of the logger. It is also the name of its file.
     * @return the logger.
     */
    public static final synchronized Logger getLogger(String LogID) {
        var LoggerforID = RegisteredLoggers.get(LogID);
        if (LoggerforID != null) {
            return LoggerforID;
        }
        LoggerforID = Logger.getLogger(LogID);
        LoggerforID.setLevel(Level.ALL);
        ensureErrorFolderExists();
        if (!isLoggingIntoFile(LoggerforID)) {
            try {
                LoggerforID.addHandler(getDefaultFileHandler(LogID));
            } catch (IOException | SecurityException ex) {
                Logger.getLogger(LoggingHelper.class.getName()).log(Level.SEVERE,"Unable to create the log file", ex);
            }
        }
        RegisteredLoggers.put(LogID, LoggerforID);
        return LoggerforID;
    }

    /**
     * Returns the default logger of the application. If many classes use it,
     * its file is large and difficult to read. So it is better to use one
     * logger for each class.
     *
     * @return the default logger.
     */
    public static final Logger getDefaultLogger() {
        return DEFAULTLOGGER;
    }

    /**
     * Returns the logger of the class that calls this function.
     *
     * @return the logger of the class, or {@link #getDefaultLogger()} if the
     * class is not known.
     */
    public static final Logger getClassLoggerForMe() {
        String caller = getCallerCallerClassName();
        if (caller != null) {
            return getLogger(caller);
        } else {
            return getDefaultLogger();
        }
    }

    /**
     * Checks if the application runs in debug mode: with a debugger, or with
     * the property debug or debug.mode.
     *
     * @return true if it runs in debug mode.
     */
    public static boolean RunningInDebugMode() {
        var propertyDebug = Boolean.getBoolean("debug.mode") || Boolean.getBoolean("debug");
        var isDebug = java.lang.management.ManagementFactory.getRuntimeMXBean().
                getInputArguments().toString().contains("jdwp");
        return propertyDebug || isDebug;
    }

    //<editor-fold defaultstate="collapsed" desc="Private Functions">
    /**
     * Finds the name of the class that called this one.
     *
     * @return the name of the class, or null if it is not known.
     */
    private static String getCallerCallerClassName() {
        StackTraceElement[] stElements = null;
        try {
            stElements = Thread.currentThread().getStackTrace();
        } catch (SecurityException err) {
            //There is no permission to read the stack.
        }
        if (stElements != null) {
            //The first elements are of Thread and of this class. The next one is the caller.
            for (StackTraceElement ste : stElements) {
                if (!ste.getClassName().equals(LoggingHelper.class.getName()) && ste.getClassName().indexOf(Thread.class.getName()) != 0) {
                    return ste.getClassName();
                }
            }
        }
        return null;
    }

    /**
     * Creates the folder of the logs, if it does not exist.
     */
    private static void EnsureLogFolderReady() throws IOException {
        if (!Files.exists(LOG_FOLDER, LinkOption.NOFOLLOW_LINKS)
                || !Files.isDirectory(LOG_FOLDER, LinkOption.NOFOLLOW_LINKS)) {
            Files.createDirectories(LOG_FOLDER);
        }
    }

    /**
     * Creates the folder of the logs, only the first time. If it fails, it
     * writes the error to the log and tries again the next time.
     */
    private static void ensureErrorFolderExists() {
        if (FolderChecked) {
            return;
        }
        try {
            EnsureLogFolderReady();
            FolderChecked = true;
        } catch (IOException ex) {
            Logger.getLogger(LoggingHelper.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    /**
     * Checks if a logger already writes to a file.
     *
     * @param test the logger to check.
     * @return true if it writes to a file.
     */
    private static boolean isLoggingIntoFile(Logger test) {
        for (var handler : test.getHandlers()) {
            if (handler instanceof FileHandler) {
                return true;
            }
        }
        return false;
    }

    /**
     * Creates the file of a logger.
     *
     * @param Name the name of the logger. The characters that a file name
     * cannot have are replaced with _.
     * @return the handler that writes to the file.
     * @throws IOException if the file cannot be created.
     */
    private static FileHandler getDefaultFileHandler(String Name) throws IOException {
        String pattern =String.format("%s/%s", LOG_FOLDER.toString(), Name.replaceAll("[\\\\/:*?\"<>|%]", "_")) + LOG_FILE_PATTERN;
        FileHandler Fhandle = new FileHandler(pattern,FILE_SIZE_LIMIT,FILE_COUNT,true);
        Fhandle.setFormatter(SimpleFormatter ? new SimpleFormatter() : new XMLFormatter());
        return Fhandle;
    }
    //</editor-fold>
}
