/*
 * Copyright © 2025-2026 Eduardo Vindas Cordoba.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.common;

/**
 * The data sizes from byte to exabyte, in decimal and binary values. For
 * example, a kilobyte is 1000 or 1024 bytes.
 *
 * @author Eduardo Vindas C
 * @version 2
 */
public enum DataSizes {
    //A zettabyte is not here, because it does not fit in a long.
    /**
     * 1000 or 1024 petabytes.
     */
    Exabyte("Exabytes", "EB", 1_000_000_000_000_000_000L, 1_152_921_504_606_846_976L),
    /**
     * 1000 or 1024 terabytes.
     */
    Petabyte("Petabytes", "PB", 1_000_000_000_000_000L, 1_125_899_906_842_624L),
    /**
     * 1000 or 1024 gigabytes.
     */
    Terabyte("Terabytes", "TB", 1_000_000_000_000L, 1_099_511_627_776L),
    /**
     * 1000 or 1024 megabytes.
     */
    Gigabyte("Gigabytes", "GB", 1000_000_000L, 1_073_741_824L),
    /**
     * 1000 or 1024 kilobytes.
     */
    Megabyte("Megabytes", "MB", 1_000_000L, 1_048_576L),
    /**
     * 1000 or 1024 bytes.
     */
    Kilobyte("Kilobytes", "KB", 1000L, 1024L),
    /**
     * One byte.
     */
    Byte("Bytes", "B", 1L, 1L);

    /**
     * One byte.
     *
     * @deprecated the name has a mistake. Use {@link #Byte}.
     */
    @Deprecated(since = "1.13")
    public static final DataSizes bytee = Byte;

    /**
     * The name of this size.
     */
    private final String Name;
    /**
     * The short name of this size, for example KB or MB.
     */
    private final String Suffix;
    /**
     * The bytes of this size in decimal values, for example 1000.
     */
    private final long DecSize;
    /**
     * The bytes of this size in binary values, for example 1024.
     */
    private final long Bytes;

    /**
     * Creates a size.
     *
     * @param name the name of the size.
     * @param suff the short name.
     * @param value the bytes in decimal values.
     * @param bibytes the bytes in binary values.
     */
    private DataSizes(String name, String suff, long value, long bibytes) {
        DecSize = value;
        Name = name;
        Suffix = suff;
        Bytes = bibytes;
    }

    /**
     * Returns the bytes of this size in binary values, for example 1024 for a
     * kilobyte.
     *
     * @return the amount of bytes.
     */
    public long size() {
        return Bytes;
    }

    /**
     * Returns the bytes of this size in decimal values, for example 1000 for a
     * kilobyte.
     *
     * @return the amount of bytes.
     */
    public long getNumericSize() {
        return DecSize;
    }

    /**
     * Returns the name of this size, for example Kilobytes.
     *
     * @return the name.
     */
    public String getName() {
        return Name;
    }

    /**
     * Returns the short name of this size, for example KB.
     *
     * @return the short name.
     */
    public String getSuffix() {
        return Suffix;
    }
}
