/*
 *  Copyright © 2024,2026 Eduardo Vindas.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.error;

import java.util.Objects;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Holds a title, a message and the stack of an error, ready to show to the
 * user.
 *
 * @author Eduardo Vindas cartman aeongames
 */
public class ErrorData {

    private final String ErrorTitle;
    private final String ErrorMessage;
    private final Throwable error;

    /**
     * Returns the message of the error, or of its cause, or a default text.
     */
    private static String findMessage(Throwable error) {
        if (error.getMessage() != null) {
            return error.getMessage();
        }
        if (error.getCause() != null && error.getCause().getMessage() != null) {
            return error.getCause().getMessage();
        }
        return "Error during the execution";
    }

    /**
     * Creates the data with the default title and the message of the error.
     *
     * @param error the error. It cannot be null.
     */
    public ErrorData(Throwable error) {
        error = Objects.requireNonNull(error, "The error cannot be null");
        ErrorTitle = "Error during the execution";
        ErrorMessage = findMessage(error);
        this.error = error;
    }

    /**
     * Creates the data with a title and a message.
     *
     * @param title the title. If it is null or blank, the default title is
     * used.
     * @param Message the message. If it is null or blank, the message of the
     * error is used.
     * @param err the error. It cannot be null.
     */
    public ErrorData(String title, String Message, Throwable err) {
        error = Objects.requireNonNull(err, "The error cannot be null");
        title = Objects.requireNonNullElse(title, "Error during the execution");
        ErrorTitle = title.strip().equals("") ? "Error during the execution" : title;
        if (Message != null && !Message.strip().equals("")) {
            ErrorMessage = Message;
        } else if (error != null) {
            ErrorMessage = findMessage(error);
        } else {
            ErrorMessage = "Error in the application. There are no details.";
        }
    }

    /**
     * Creates the data with the default title.
     *
     * @param Message the message. If it is null or blank, the message of the
     * error is used.
     * @param err the error. It cannot be null.
     */
    public ErrorData(String Message, Throwable err) {
        error = Objects.requireNonNull(err, "The error cannot be null");
        ErrorTitle = "Error during the execution";
        if (Message != null && !Message.strip().equals("")) {
            ErrorMessage = Message;
        } else if (error != null) {
            ErrorMessage = findMessage(error);
        } else {
            ErrorMessage = "Error in the application. There are no details.";
        }
    }

    /**
     * Returns the title.
     *
     * @return the title. It is never null or blank.
     */
    public String getErrorTitle() {
        return ErrorTitle;
    }

    /**
     * Returns the title.
     *
     * @return the title.
     * @deprecated the name has a mistake. Use {@link #getErrorTitle()}.
     */
    @Deprecated(since = "1.13")
    public String getErrorTittle() {
        return getErrorTitle();
    }

    /**
     * Returns the message.
     *
     * @return the message. It is never null.
     */
    public String getErrorMessage() {
        return ErrorMessage;
    }

    /**
     * Returns the stack of the error as text.
     *
     * @return the text of the stack.
     * @see Throwable#printStackTrace(java.io.PrintWriter)
     */
    public String getErrorStack() {
      return getStackStringForError(error);
    }

    /**
     * Returns the stack of any error as text.
     *
     * @param Error the error. It cannot be null.
     * @return the text of the stack.
     * @see Throwable#printStackTrace(java.io.PrintWriter)
     */
    public static final String getStackStringForError(Throwable Error) {
        String ErrorStackString = "";
        try (StringWriter writer = new StringWriter()) {
            try (PrintWriter out = new PrintWriter(writer)) {
                Error.printStackTrace(out);
                //flush is not needed, because StringWriter does nothing with it.
                ErrorStackString = writer.toString();
            }
        } catch (IOException e) {
        }
        return ErrorStackString;
    }
}
