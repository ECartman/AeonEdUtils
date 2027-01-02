/* 
 *  Copyright © 2024,2027 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.data;

/**
 * Holds two values. It is not intended to be used as an index, just as a pair
 * of values. Both values can be null.
 *
 * @param <L> the type of the left value
 * @param <R> the type of the right value
 * @param left the left value
 * @param right the right value
 * @author Eduardo V
 */
public record Pair<L, R>(L left, R right) {

}
