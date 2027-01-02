/* 
 *  Copyright © 2026-2027 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.file;

import static org.junit.jupiter.api.Assertions.*;

import com.aeongames.edi.utils.file.PropertiesHelper.Response;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InaccessibleObjectException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PropertiesHelperTest {

    private static final String RESOURCE = "/com/aeongames/edi/utils/file/test.properties";

    @TempDir
    Path folder;

    private Path write(String name, String text) throws IOException {
        return Files.writeString(folder.resolve(name), text);
    }

    private static InputStream stream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.ISO_8859_1));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void savesAndReadsTheSameValues(boolean xml) throws IOException {
        var original = new PropertiesHelper(write("a.properties", "color=blue\nsize=3"));
        var copy = folder.resolve("new file");
        assertTrue(original.saveCopy(copy, "a header", xml), "the file does not exist yet");
        var read = new PropertiesHelper(copy, xml);
        assertEquals("blue", read.getProperty("color"));
        assertEquals("3", read.getProperty("size"));
        assertNull(read.getProperty("other"));
        //It is saved in the same format that was read.
        read.setProperty("color", "red");
        assertEquals(Response.SAVED, read.saveIfNeeded());
        assertEquals("red", new PropertiesHelper(copy, xml).getProperty("color"));
    }

    @Test
    void thereAreNoChangesAfterSaving() throws IOException {
        var file = write("a.properties", "color=blue");
        var properties = new PropertiesHelper(file);
        assertEquals(Response.NOREQUIRED, properties.saveIfNeeded());
        properties.setProperty("color", "red");
        assertTrue(properties.hasUnsavedChanges());
        assertEquals(Response.SAVED, properties.saveIfNeeded());
        assertFalse(properties.hasUnsavedChanges());
        assertEquals(Response.NOREQUIRED, properties.saveIfNeeded());
    }

    @Test
    void savingInAnotherFileDoesNotForgetTheChanges() throws IOException {
        var file = write("a.properties", "color=blue");
        var properties = new PropertiesHelper(file);
        properties.setProperty("color", "red");
        assertEquals(Response.SAVED, properties.saveIfNeeded(folder.resolve("b.properties"), null, false));
        assertEquals(Response.SAVED, properties.saveIfNeeded());
        assertEquals("red", new PropertiesHelper(file).getProperty("color"));
    }

    @Test
    void aNewStartForgetsThePreviousFile() throws IOException {
        var first = write("a.properties", "color=blue\nsize=3");
        var second = write("b.properties", "color=red");
        var properties = new PropertiesHelper(first);
        properties.loadFileProperties(second, false, false);
        assertEquals(0, properties.reloadSettings());
        assertNull(properties.getProperty("size"));
        assertEquals(List.of(second.toAbsolutePath()), properties.getAllFilesLoaded());
        properties.setProperty("color", "green");
        assertEquals(Response.SAVED, properties.saveIfNeeded());
        assertEquals("blue", new PropertiesHelper(first).getProperty("color"));
        assertEquals("green", new PropertiesHelper(second).getProperty("color"));
        properties.loadStreamProperties(() -> stream("color=black"), false, false);
        properties.setProperty("color", "white");
        assertEquals(Response.FILENOTSET, properties.saveIfNeeded());
        assertEquals("green", new PropertiesHelper(second).getProperty("color"));
    }

    @Test
    void joinedFilesAreSavedInTheFirstOne() throws IOException {
        var first = write("a.properties", "color=blue");
        var properties = new PropertiesHelper(first);
        properties.loadFileProperties(write("b.properties", "size=3"), true, false);
        assertEquals(first.toAbsolutePath(), properties.getInPlaceSaveLocation());
    }

    @Test
    void tellsIfItCannotSave() throws IOException {
        var properties = new PropertiesHelper(() -> stream("color=blue"), false);
        properties.setProperty("color", "red");
        assertEquals(Response.FILENOTSET, properties.saveIfNeeded());
        assertEquals(Response.ERROR, properties.saveIfNeeded(folder.resolve("missing/a.properties"), null, false));
        assertTrue(properties.hasUnsavedChanges());
        assertEquals(Response.SAVED, properties.saveIfNeeded(folder.resolve("a.properties"), null, false));
        assertFalse(properties.hasUnsavedChanges());
    }

    @Test
    void nullRemovesTheProperty() throws IOException {
        var file = write("a.properties", "color=blue");
        var properties = new PropertiesHelper(file);
        assertNull(properties.setProperty("other", null));
        assertNull(properties.setProperty("other", " "));
        assertEquals("blue", properties.setProperty("color", "blue"));
        assertFalse(properties.hasUnsavedChanges());
        assertEquals("blue", properties.setProperty("color", null));
        assertEquals(Response.SAVED, properties.saveIfNeeded());
        assertNull(new PropertiesHelper(file).getProperty("color"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"color=blue", "color=\\u00zz"})
    void alwaysClosesWhatItReads(String text) {
        var opened = new AtomicInteger();
        var closed = new AtomicInteger();
        try {
            new PropertiesHelper(() -> {
                opened.incrementAndGet();
                return new ByteArrayInputStream(text.getBytes(StandardCharsets.ISO_8859_1)) {
                    @Override
                    public void close() {
                        closed.incrementAndGet();
                    }
                };
            }, false).reloadSettings();
            assertEquals(2, opened.get());
        } catch (IOException | IllegalArgumentException ex) {
            assertEquals(1, opened.get());
        }
        assertEquals(opened.get(), closed.get());
    }

    @Test
    void reloadReadsEverythingAgainInTheSameOrder() throws IOException {
        var first = write("z.properties", "color=blue\nsize=3");
        var second = write("a.properties", "color=red");
        var properties = new PropertiesHelper(first);
        properties.loadFileProperties(second, true, false);
        properties.loadStreamProperties(() -> stream("size=5"), true, false);
        properties.setProperty("color", "green");
        assertEquals(0, properties.reloadSettings());
        assertFalse(properties.hasUnsavedChanges());
        assertEquals("red", properties.getProperty("color"));
        assertEquals("5", properties.getProperty("size"));
        assertEquals(List.of(first.toAbsolutePath(), second.toAbsolutePath()), properties.getAllFilesLoaded());
        Files.delete(second);
        assertEquals(1, properties.reloadSettings());
        assertEquals("blue", properties.getProperty("color"));
    }

    @Test
    void aFileThatCannotBeReadChangesNothing() throws IOException {
        var properties = new PropertiesHelper(write("a.properties", "color=blue"));
        assertThrows(IOException.class, () -> properties.loadFileProperties(folder.resolve("missing"), false, false));
        assertThrows(IOException.class, () -> properties.loadFileProperties(folder, false, false));
        assertThrows(IOException.class, () -> properties.loadStreamProperties(() -> null, false, false));
        assertEquals("blue", properties.getProperty("color"));
        assertEquals(0, properties.reloadSettings());
    }

    @Test
    void readsAResource() throws IOException {
        assertEquals("blue", new PropertiesHelper(RESOURCE, false, PropertiesHelperTest.class).getProperty("color"));
        assertEquals("blue", new PropertiesHelper("test.properties", false, PropertiesHelperTest.class).getProperty("color"));
        assertEquals("blue", new PropertiesHelper(() -> PropertiesHelperTest.class.getResourceAsStream(RESOURCE), false).getProperty("color"));
        assertNull(new PropertiesHelper(" ", false, null).getProperty("color"));
        assertThrows(IOException.class, () -> new PropertiesHelper("missing.properties", false, PropertiesHelperTest.class));
        assertThrows(IOException.class, () -> new PropertiesHelper("/missing.properties", false, PropertiesHelperTest.class));
    }

    /**
     * The packages of Java are not open to this library.
     */
    @ParameterizedTest
    @ValueSource(strings = {"a.properties", "/java/lang/a.properties", "ref/a.properties"})
    void explainsThatThePackageIsNotOpen(String resource) {
        var error = assertThrows(InaccessibleObjectException.class, () -> new PropertiesHelper(resource, false, Object.class));
        assertTrue(error.getMessage().contains("module-info of java.base: opens java.lang"), error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void createsAFileThatDoesNotExist(boolean xml) throws IOException {
        var file = folder.resolve("new.settings");
        var settings = PropertiesHelper.openOrCreate(file, xml);
        assertEquals(Response.NOREQUIRED, settings.saveIfNeeded());
        assertFalse(Files.exists(file), "there is nothing to save yet");
        settings.setProperty("size", "3");
        settings.setProperty("color", "blue");
        assertEquals(Response.SAVED, settings.saveIfNeeded());
        settings.setProperty("color", "red");
        assertEquals(0, settings.reloadSettings());
        assertEquals("blue", settings.getProperty("color"));
        assertEquals(List.of("color", "size"), List.copyOf(PropertiesHelper.openOrCreate(file, xml).getPropertyNames()));
    }

    @Test
    void aDamagedFileIsNotReplaced() throws IOException {
        var text = "<properties><entry key=\"a\">1</entry>";
        var file = write("damaged.xml", text);
        assertThrows(IOException.class, () -> PropertiesHelper.openOrCreate(file, true));
        assertThrows(IOException.class, () -> PropertiesHelper.openOrCreate(folder, false));
        assertEquals(text, Files.readString(file));
    }

    @Test
    void theNamesAreACopy() throws IOException {
        var settings = new PropertiesHelper(write("a.properties", "b=1\na=2"));
        settings.getPropertyNames().clear();
        assertEquals(List.of("a", "b"), List.copyOf(settings.getPropertyNames()));
    }
}
