/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.common;

import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Checks if a character set works with ASCII or with Base64.
 *
 * @author Eduardo Vindas
 */
public final class CharsetCompatibilityChecker {

    /**
     * The byte order mark (BOM) of UTF-16 and UTF-32, with the highest byte
     * first. With the lowest byte first, it is FF FE.
     */
    private static final byte[] BYTE_ORDER_MARK_BYTES = {(byte) 0xFE, (byte) 0xFF};
    /**
     * A character set that contains ASCII, and uses one byte for each
     * character. So it can also be used for Base64 text.
     */
    public static final Charset ASCII_PLUS = StandardCharsets.ISO_8859_1;
    /**
     * The characters of Base64, from the tables 1 and 2 of RFC 4648. Their
     * order is not important here.
     */
    private static final char[] toBase64Map = {
        'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'M',
        'N', 'O', 'P', 'Q', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z',
        'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i', 'j', 'k', 'l', 'm',
        'n', 'o', 'p', 'q', 'r', 's', 't', 'u', 'v', 'w', 'x', 'y', 'z',
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
        '+', '/', '-', '_', '='
    };

    /**
     * Checks if a character set writes the ASCII characters with the same bytes
     * as ASCII: one byte for each character, with the same value.
     *
     * @param charset the character set to check.
     * @return true if it is compatible with ASCII.
     */
    public static boolean isAsciiByteCompatible(Charset charset) {
        if (!charset.canEncode()) {
            return false;
        }
        CharsetEncoder encoder = charset.newEncoder();
        for (int i = 0; i <= 0x7F; i++) { // ASCII range
            char c = (char) i;
            if (!encoder.canEncode(c)) {
                return false;
            }
            byte[] encodedBytes = String.valueOf(c).getBytes(charset);
            if (encodedBytes.length != 1 || (encodedBytes[0] & 0xFF) != i) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if a character set writes these characters with the same number as
     * ASCII. The amount and the order of the bytes can be different.
     * <p>
     * For example, the letter A is 41 in ASCII, 0041 in UTF-16 and 00000041 in
     * UTF-32. The number is the same, so these character sets pass the check.
     *
     * @param charset the character set to check.
     * @param checkMap the characters to check.
     * @return true if all the characters have the same number as in ASCII.
     */
    public static boolean isAsciiNumericCompatible(Charset charset, final char checkMap[]) {
        if (!charset.canEncode()) {
            return false;
        }
        CharsetEncoder encoder = charset.newEncoder();
        for (char c : checkMap) {
            if (!encoder.canEncode(c)) {
                return false;
            }
            byte[] encodedBytes = String.valueOf(c).getBytes(charset);
            RemoveBOM(charset, encodedBytes);
            boolean found = c == 0;
            for (byte value : encodedBytes) {
                if (value == 0) {
                    continue;
                }
                //Only one byte can have a value, and it must be the ASCII value.
                if (found || (value & 0xFF) != c) {
                    return false;
                }
                found = true;
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    /**
     * Replaces the byte order mark (BOM) with zeros, if there is one, and finds
     * the order of the bytes.
     *
     * @param charset the character set of the bytes.
     * @param encoded the bytes to check. They are changed.
     * @return true if the highest byte is the first one (big endian).
     */
    public static boolean RemoveBOM(Charset charset, byte[] encoded) {
        Objects.requireNonNull(encoded);
        if (encoded.length <= 1) {
            return false;
        }
        if (encoded.length >= 2) {
            if ((encoded[0] == BYTE_ORDER_MARK_BYTES[0] && encoded[1] == BYTE_ORDER_MARK_BYTES[1])) {
                encoded[0] = 0x0;
                encoded[1] = 0x0;
                return true;
            } else if ((encoded[0] == BYTE_ORDER_MARK_BYTES[1] && encoded[1] == BYTE_ORDER_MARK_BYTES[0])) {
                encoded[0] = 0x0;
                encoded[1] = 0x0;
                return false;
            }
        }
        if (encoded.length >= 4) {
            if ((encoded[0] == (byte) 0x00 && encoded[1] == (byte) 0x00
                    && encoded[2] == BYTE_ORDER_MARK_BYTES[0] && encoded[3] == BYTE_ORDER_MARK_BYTES[1])) {
                encoded[2] = 0x0;
                encoded[3] = 0x0;
                return true;
            //This case never happens: the check of the first 2 bytes already finds it.
            } else if ((encoded[0] == BYTE_ORDER_MARK_BYTES[1] && encoded[1] == BYTE_ORDER_MARK_BYTES[0]
                    && encoded[2] == (byte) 0x00 && encoded[3] == (byte) 0x00)) {
                encoded[0] = 0x0;
                encoded[1] = 0x0;
                return false;
            }
        }
        //There is no mark, so the name can tell the order.
        String name = charset.name();
        if (name.contains("BE")) {
            return true;
        } else if (name.contains("LE")) {
            return false;
        }
        //The name does not tell it. So look for the first byte with a value. It is enough
        //to check 16 bytes: they are at least 4 characters of UTF-32.
        var limitloop=encoded.length >16 ? 16 : encoded.length;
        for (int i = 0; i < limitloop ; i++) {
            if (encoded[i] != (byte) 0x00) {
                if (i == 0) {
                    return false;
                } else if (i == encoded.length - 1) {
                    return true;
                }
            }
        }
        return false; //not known
    }

    /**
     * Checks if Base64 text can be written with a character set. All the
     * characters of Base64 (A-Z, a-z, 0-9, +, /, -, _ and =) must have the same
     * number as in ASCII.
     * <p>
     * UTF-8 passes the check, and it uses one byte for each character. UTF-16
     * and UTF-32 also pass it, but they use 2 or 4 bytes. So a program that
     * compares the bytes directly does not work with them. {@link
     * SkipInputStream} can read that text.
     *
     * @param charset the character set to check.
     * @return true if it can be used for Base64 text.
     * @see #isAsciiNumericCompatible(Charset, char[])
     */
    public static boolean charsetCompatibleWithBase64(Charset charset) {
        return isAsciiNumericCompatible(charset, toBase64Map);
    }

}
