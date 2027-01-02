/* 
 *  Copyright © 2024-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.file;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InaccessibleObjectException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * This class loads and saves the data of one or more properties files. A
 * properties file is a text file with this pattern:<br>
 * variable=value <br>
 * ... <br>
 * #comment ... <br>
 * and so on. It is useful to read settings that the user can edit. This class
 * can also use the XML schema of Sun, now Oracle.
 *
 * @author Eduardo Vindas
 * @version 2.0
 */
public final class PropertiesHelper {

    /**
     * The possible results of saving.
     */
    public enum Response {

        SAVED,
        NOREQUIRED,
        ERROR,
        FILENOTSET;
    }

    /**
     * Opens the data of some properties. It is called again each time that the
     * settings are reloaded, so it must return a new stream each time.
     */
    @FunctionalInterface
    public interface StreamSource {

        /**
         * @return a new stream with the data, or null if it does not exist.
         * {@link PropertiesHelper} closes it.
         * @throws IOException if the data cannot be opened
         */
        InputStream open() throws IOException;
    }

    /**
     * Identifies a resource. The same name can be a different resource for
     * another class.
     */
    private record ResourceKey(Class<?> callerClass, String name) {

    }

    private record LoadedSource(StreamSource source, boolean xml) {

    }

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss");
    private Path saveLocation = null;
    /**
     * Whether the data was read from XML, and therefore must be saved as XML.
     */
    private boolean readSafeAsXML = false;
    /**
     * Refer to {@link java.util.Properties} for more details about this object.
     * This table holds all the properties that this class loaded, and the ones
     * that were added to it.
     */
    private final Properties propertiesTable = new Properties();
    /**
     * Whether the properties have changes that are not saved. Note: loading
     * properties from a file into this class does not count as a change.
     */
    private boolean hasChanges = false;
    /**
     * Everything that was loaded, in order, because a later value replaces an
     * earlier one. The key is a {@link Path}, a {@link ResourceKey} or a {@link
     * StreamSource}.
     */
    private final Map<Object, LoadedSource> loadedSources = new LinkedHashMap<>();

    /**
     * Creates a new instance that loads its properties from the specified file.
     *
     * @param file the file to load the settings from.
     * @throws IOException if there is an error loading the data from the file
     */
    public PropertiesHelper(Path file) throws IOException {
        this(file, false);
    }

    /**
     * Creates a new instance that loads its properties from the specified file.
     *
     * @param file the file to load the settings from.
     * @param xml true if the file is XML, false if it is a properties file
     * @throws IOException if there is an error loading the data from the file
     */
    public PropertiesHelper(Path file, boolean xml) throws IOException {
        loadFileProperties(file, false, xml);
    }

    /**
     * Creates a new instance that loads its properties from a resource. If the
     * name is null or blank, it starts empty.
     *
     * @param resourceName the internal resource to read
     * @param xml true if the resource is XML, false if it is a properties file
     * @param internalLoadClass the class that asks for the resource
     * @throws IOException if the resource cannot be found or loaded
     * @throws InaccessibleObjectException if the module of the class does not
     * open the package of the resource to this library
     * @see #PropertiesHelper(StreamSource, boolean)
     */
    public PropertiesHelper(String resourceName, boolean xml, Class<?> internalLoadClass) throws IOException {
        if (Objects.nonNull(resourceName) && !resourceName.isBlank()) {
            loadResourceProperties(resourceName, internalLoadClass, false, xml);
        }
    }

    /**
     * Creates a new instance that loads its properties from a stream that the
     * caller opens. It is the easiest way to read a resource of another module,
     * because that module does not need to open its package:
     * {@snippet :
     * new PropertiesHelper(() -> MyClass.class.getResourceAsStream("my.properties"), false);
     * }
     *
     * @param source opens the data
     * @param xml true if the data is XML, false if it is a properties file
     * @throws IOException if the data does not exist or cannot be read
     */
    public PropertiesHelper(StreamSource source, boolean xml) throws IOException {
        loadStreamProperties(source, false, xml);
    }

    private PropertiesHelper() {
    }

    /**
     * Loads the settings of a file, or starts empty if the file does not exist
     * yet. Then {@link #saveIfNeeded()} creates it, but not its folder.
     *
     * @param file the file to load the settings from, and to save them in.
     * @param xml true if the file is XML, false if it is a properties file
     * @return the settings.
     * @throws IOException if the file exists but it cannot be read. Saving new
     * settings in it would delete the ones that it has.
     */
    public static PropertiesHelper openOrCreate(Path file, boolean xml) throws IOException {
        if (!Files.notExists(file)) {
            return new PropertiesHelper(file, xml);
        }
        var settings = new PropertiesHelper();
        var absolute = file.toAbsolutePath();
        settings.saveLocation = absolute;
        settings.readSafeAsXML = xml;
        settings.loadedSources.put(absolute, new LoadedSource(() -> openFile(absolute), xml));
        return settings;
    }

    /**
     * Loads the settings of a file and, if specified, adds them to the ones
     * already loaded. Please be aware that this overwrites the settings with
     * the same name, even if they have not been saved. If concat is false, all
     * the previous settings and files are forgotten, and the settings are saved
     * in this file from now on. If the file cannot be read, nothing changes.
     *
     * @param filePath the path of the file to read.
     * @param concat true to add the settings to the ones already loaded.
     * @param xml true if the file is XML, false if it is a properties file
     * @throws java.io.IOException if the file cannot be read
     */
    public synchronized void loadFileProperties(Path filePath, boolean concat, boolean xml) throws java.io.IOException {
        var absolute = filePath.toAbsolutePath();
        load(absolute, new LoadedSource(() -> openFile(absolute), xml), concat);
        if (saveLocation == null) {
            readSafeAsXML = xml;
            saveLocation = absolute;
        }
    }

    private static InputStream openFile(Path filePath) throws IOException {
        if (!Files.isRegularFile(filePath)) {
            throw new FileNotFoundException("The file does not exist or is a directory");
        }
        if (!Files.isReadable(filePath)) {
            throw new IOException("The file cannot be read");
        }
        return Files.newInputStream(filePath);
    }

    /**
     * Loads the settings of a resource. If concat is false, all the previous
     * settings and files are forgotten, so there is no file to save in. If the
     * resource cannot be read, nothing changes.
     *
     * @param resourceName the internal resource to read
     * @param callerClass the class that asks for the resource
     * @param concat true to add the values, false to start from zero and remove
     * all the new variables and changes
     * @param xml true if the file is XML, false if it is a properties file
     * @throws java.io.IOException if the resource cannot be found or loaded.
     * @throws InaccessibleObjectException if the module of the class does not
     * open the package of the resource to this library
     * @see #loadStreamProperties(StreamSource, boolean, boolean)
     */
    public synchronized void loadResourceProperties(String resourceName, Class<?> callerClass, boolean concat, boolean xml) throws java.io.IOException {
        Class<?> owner = Objects.requireNonNullElse(callerClass, getClass());
        checkResourceAccess(resourceName, owner);
        load(new ResourceKey(owner, resourceName), new LoadedSource(() -> owner.getResourceAsStream(resourceName), xml), concat);
    }

    /**
     * Java returns null both for a resource that does not exist and for one in
     * a package that is not open to this module. This tells them apart.
     */
    private static void checkResourceAccess(String resourceName, Class<?> callerClass) {
        var owner = callerClass.getModule();
        var reader = PropertiesHelper.class.getModule();
        var packageName = getResourcePackage(resourceName, callerClass);
        //Only the resources inside a package are protected. META-INF, for example, is not a package.
        if (owner.getPackages().contains(packageName) && !owner.isOpen(packageName, reader)) {
            throw new InaccessibleObjectException(String.format(
                    "%s cannot read the resource %s. Open the stream in your own code, or add this to the module-info of %s: opens %s%s;",
                    reader, resourceName, owner.getName(), packageName, reader.isNamed() ? " to " + reader.getName() : ""));
        }
    }

    private static String getResourcePackage(String resourceName, Class<?> callerClass) {
        var folder = resourceName.substring(0, Math.max(resourceName.lastIndexOf('/'), 0)).replace('/', '.');
        if (resourceName.startsWith("/")) {
            return folder.isEmpty() ? "" : folder.substring(1);
        }
        return folder.isEmpty() ? callerClass.getPackageName() : callerClass.getPackageName() + "." + folder;
    }

    /**
     * Loads the settings of a stream that the caller opens. If concat is false,
     * all the previous settings and files are forgotten, so there is no file to
     * save in. If the stream cannot be read, nothing changes.
     *
     * @param source opens the data
     * @param concat true to add the values, false to start from zero and remove
     * all the new variables and changes
     * @param xml true if the data is XML, false if it is a properties file
     * @throws IOException if the data does not exist or cannot be read
     */
    public synchronized void loadStreamProperties(StreamSource source, boolean concat, boolean xml) throws IOException {
        load(Objects.requireNonNull(source), new LoadedSource(source, xml), concat);
    }

    private void load(Object key, LoadedSource loaded, boolean concat) throws IOException {
        var values = read(loaded);
        if (!concat) {
            propertiesTable.clear();
            hasChanges = false;
            //Saving the new values in the previous file would replace its own ones.
            loadedSources.clear();
            saveLocation = null;
        }
        propertiesTable.putAll(values);
        //Without this, a source that is loaded again would keep its old position.
        loadedSources.remove(key);
        loadedSources.put(key, loaded);
    }

    /**
     * {@link Properties} does not close the stream that it reads, so it is
     * closed here.
     */
    private static Properties read(LoadedSource loaded) throws IOException {
        var values = new Properties();
        try (var stream = loaded.source().open()) {
            if (stream == null) {
                throw new IOException("The resource does not exist");
            }
            if (loaded.xml()) {
                values.loadFromXML(stream);
            } else {
                values.load(stream);
            }
        }
        return values;
    }

    /**
     * Loads all the settings again, in the same order. It removes all the
     * current changes and everything that is cached.
     *
     * @return how many files or resources could not be loaded
     */
    public synchronized int reloadSettings() {
        int loadFails = 0;
        propertiesTable.clear();
        hasChanges = false;
        for (var loaded : loadedSources.values()) {
            try {
                propertiesTable.putAll(read(loaded));
            } catch (IOException e) {
                loadFails++;
            }
        }
        return loadFails;
    }

    /**
     * Tells if there are changes that are not stored in the file.
     *
     * @return true if there are changes to save
     */
    public synchronized boolean hasUnsavedChanges() {
        return hasChanges;
    }

    /**
     * Returns the place (if any) where the settings will be saved. If no file
     * is loaded, or all the resources are internal, the changes to the
     * properties will not be saved.
     *
     * @return the path of the file, or null if all the settings come from
     * internal resources.
     */
    public synchronized Path getInPlaceSaveLocation() {
        return saveLocation;
    }

    /**
     * Returns the paths of the files loaded into this object. If there are
     * none, it returns an empty list.
     *
     * @return the list with the paths of all the loaded files.
     */
    public synchronized LinkedList<Path> getAllFilesLoaded() {
        var fileList = new LinkedList<Path>();
        for (var key : loadedSources.keySet()) {
            if (key instanceof Path file) {
                fileList.add(file);
            }
        }
        return fileList;
    }

    /**
     * Saves the settings to a file, if they have changes. If the settings have
     * their own file and this is another one, the changes are still pending for
     * their own file.
     *
     * @param fileLocation the file to write to
     * @param headerInfo a header comment.
     * @param xml whether to save as XML or not.
     * @return the result, which also tells if it was not necessary to save (the
     * values have not changed)
     */
    public synchronized Response saveIfNeeded(Path fileLocation, String headerInfo, boolean xml) {
        if (!hasChanges) {
            return Response.NOREQUIRED;
        }
        if (!saveCopy(fileLocation, headerInfo, xml)) {
            return Response.ERROR;
        }
        if (saveLocation == null || saveLocation.equals(fileLocation.toAbsolutePath())) {
            hasChanges = false;
        }
        return Response.SAVED;
    }

    /**
     * Saves the settings to the settings file (the one that was specified, or
     * the one from which the settings were loaded). If no file is set, it saves
     * nothing. This method cannot save to internal resources.
     *
     * @return the result, which also tells if no file is set, or if it was not
     * necessary to save (the values have not changed)
     */
    public synchronized Response saveIfNeeded() {
        if (!hasChanges) {
            return Response.NOREQUIRED;
        }
        if (saveLocation == null) {
            return Response.FILENOTSET;
        }
        return saveIfNeeded(saveLocation,
                "Last modification of the properties file: " + DATE_FORMAT.format(LocalDateTime.now()),
                readSafeAsXML);
    }

    /**
     * Saves a copy of the settings, even if they have no changes. It creates the
     * file if it does not exist, but not its folder. For better performance,
     * please consider using {@link #saveIfNeeded(java.nio.file.Path,
     * java.lang.String, boolean)}.
     *
     * @param fileLocation the path where a copy of the properties is created
     * @param headerInfo the text to save as the header
     * @param xml true to save as XML
     * @return whether it was saved.
     */
    public synchronized boolean saveCopy(Path fileLocation, String headerInfo, boolean xml) {
        try (var stream = Files.newOutputStream(fileLocation)) {
            if (xml) {
                propertiesTable.storeToXML(stream, headerInfo);
            } else {
                propertiesTable.store(stream, headerInfo);
            }
            return true;
        } catch (IOException ex) {
            return false;
        }
    }

    /**
     * Reads a property. If it is not found, it returns null.
     *
     * @param keyName the name of the property
     * @return the value of that property, or null if it was not found
     */
    public synchronized String getProperty(String keyName) {
        return propertiesTable.getProperty(keyName);
    }

    /**
     * Returns the names of all the properties.
     *
     * @return a copy of the names, in alphabetical order.
     */
    public synchronized SortedSet<String> getPropertyNames() {
        return new TreeSet<>(propertiesTable.stringPropertyNames());
    }

    /**
     * Changes the value of a property, or adds the property. A new property
     * with a blank value is not added.
     *
     * @param keyName the name of the property to change or add
     * @param value the new value, or null to remove the property.
     * @return the old value, or null if there was none.
     */
    public synchronized Object setProperty(String keyName, String value) {
        var oldValue = propertiesTable.getProperty(keyName);
        if (Objects.equals(oldValue, value)) {
            return oldValue;
        }
        if (oldValue == null && value.isBlank()) {
            return null;
        }
        hasChanges = true;
        return value == null ? propertiesTable.remove(keyName) : propertiesTable.setProperty(keyName, value);
    }
}
