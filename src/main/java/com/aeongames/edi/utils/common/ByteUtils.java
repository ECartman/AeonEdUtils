/*
 *   Copyright © 2018,2025-2026 Eduardo Vindas Cordoba.
 *  
 *   This Source Code Form is subject to the terms of the Mozilla Public
 *   License, v. 2.0. If a copy of the MPL was not distributed with this
 *   file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.common;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Converts bytes to text and back, and puts values in a {@link ByteBuffer}.
 *
 * @author Eduardo Vindas
 */
public class ByteUtils {

    /**
     * Reverses the order of the bytes. It changes the same array.
     *
     * @param data the array to reverse.
     * @return the same array.
     */
    public static byte[] reverse(final byte[] data) {
        for (int i = 0, j = data.length - 1; i < data.length / 2; i++, j--) {
            data[i] ^= data[j];
            data[j] ^= data[i];
            data[i] ^= data[j];
        }
        return data;
    }

    /**
     * Converts bytes to hexadecimal text, for example 0aff.
     *
     * @param Array the bytes.
     * @return the text, with 2 digits for each byte.
     */
    public static String byteArrayToString(final byte Array[]){
        Objects.requireNonNull(Array,"The byte array cannot be null");
        StringBuilder hexString = new StringBuilder();
        for (byte byte_data:Array) {
            String hex = Integer.toHexString(0xff & byte_data);//without the sign
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }
    
    /**
     * Converts all the bytes of a buffer to hexadecimal text. It reads from the
     * start of the buffer to its limit, and the position is 0 at the end.
     *
     * @param buffer the buffer to convert.
     * @return the text, with 2 digits for each byte.
     */
    public static String byteArrayToString(final ByteBuffer buffer){
        Objects.requireNonNull(buffer,"The buffer cannot be null");
        buffer.rewind();
        int num=buffer.remaining();
        byte values[]= new byte[num];
        buffer.get(values);
        buffer.rewind();
        return byteArrayToString(values);
    }

    /**
     * Converts hexadecimal text to bytes. The first 2 digits are the first
     * byte. Use {@link #reverse(byte[])} for the other order.
     *
     * @param hex the text, with 2 digits for each byte.
     * @return the bytes.
     * @throws NumberFormatException if a digit is missing or wrong.
     */
    public static byte[] hexToBytes(String hex) {
        Objects.requireNonNull(hex, "The hexadecimal text cannot be null");
        if (hex.length() % 2 != 0) {
            throw new NumberFormatException("Each byte needs 2 hexadecimal digits, but there are " + hex.length() + " digits");
        }
        final byte values[] = new byte[hex.length() / 2];
        for (int i = 0; i < values.length; i++) {
            int index = i * 2;
            values[i] = (byte) (HexFormat.fromHexDigit(hex.charAt(index)) << 4 | HexFormat.fromHexDigit(hex.charAt(index + 1)));
        }
        return values;
    }
    
    /**
     * Returns a read-only buffer with one byte.
     *
     * @param data the value.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toByteBuff(final byte data) {
        return ByteBuffer.allocate(1).put(data).flip().asReadOnlyBuffer();
    }
    
    /**
     * Returns a read-only buffer with a copy of the data. So a later change of
     * the array does not change the buffer.
     *
     * @param data the bytes to copy.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toByteBuff(final byte[] data) {
        return ByteBuffer.allocate(data.length).put(data).flip().asReadOnlyBuffer();
    }
    /**
     * The same as {@link #toByteBuff(byte[])}, which already copies the data.
     *
     * @param data the bytes to copy.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toSafeByteBuff(byte[] data){
        final byte[] immutablearray= Arrays.copyOf(data, data.length);
        return toByteBuff(immutablearray);
    }

    /**
     * Returns a read-only buffer with the 2 bytes of a short. The highest byte
     * is the first one.
     *
     * @param data the value.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toByteBuff(final short data) {
        return ByteBuffer.allocate(2).putShort(data).flip().asReadOnlyBuffer();
    }

    /**
     * Returns a read-only buffer with the 2 bytes of a character. The highest
     * byte is the first one.
     *
     * @param data the value.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toByteBuff(char data) {
        return ByteBuffer.allocate(2).putChar(data).flip().asReadOnlyBuffer();
    }

    /**
     * Returns a read-only buffer with the 4 bytes of an integer. The highest
     * byte is the first one.
     *
     * @param data the value.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toByteBuff(int data) {
        return ByteBuffer.allocate(4).putInt(data).flip().asReadOnlyBuffer();
    }

    /**
     * Returns a read-only buffer with the 8 bytes of a long. The highest byte
     * is the first one.
     *
     * @param data the value.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toByteBuff(long data) {
        return ByteBuffer.allocate(8).putLong(data).flip().asReadOnlyBuffer();
    }

    /**
     * Returns a read-only buffer with the 4 bytes of a float. The highest byte
     * is the first one.
     *
     * @param data the value.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toByteBuff(float data) {
        return ByteBuffer.allocate(4).putFloat(data).flip().asReadOnlyBuffer();
    }

    /**
     * Returns a read-only buffer with the 8 bytes of a double. The highest byte
     * is the first one.
     *
     * @param data the value.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toByteBuff(double data) {
        return ByteBuffer.allocate(8).putDouble(data).flip().asReadOnlyBuffer();
    }

    /**
     * Returns a read-only buffer with one byte: 1 for true, and 0 for false.
     *
     * @param data the value.
     * @return the buffer, ready to be read.
     */
    public static final ByteBuffer toByteBuff(boolean data) {
        return ByteBuffer.allocate(1).put((byte) (data ? 0x01 : 0x00)).flip().asReadOnlyBuffer();
    }

}