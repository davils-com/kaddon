/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.remote.message

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.internal.isTextMap
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableMap

/**
 * The settings of the addon, which the server sends once, after the archive. A setting may be a secret: the text form
 * shows how many there are, never a key or a value.
 *
 * @constructor Checks and copies the settings.
 * @param values the settings by key, at most [Limits.MAX_SETTINGS], each key from 1 to [Limits.MAX_SETTING_KEY_LENGTH]
 *   and each value at most [Limits.MAX_SETTING_VALUE_LENGTH] UTF-16 code units, without a lone surrogate.
 * @throws IllegalArgumentException if there are too many settings or one breaks its limits.
 * @since 1.0.0
 */
public class Settings(values: Map<String, String>) : Message {
    init {
        require(values.size <= Limits.MAX_SETTINGS) { "There are at most ${Limits.MAX_SETTINGS} settings" }
        val isValid = isTextMap(
            values = values,
            maxKeyLength = Limits.MAX_SETTING_KEY_LENGTH,
            maxValueLength = Limits.MAX_SETTING_VALUE_LENGTH,
        )
        require(isValid) { "A setting is too long or holds a lone surrogate" }
    }

    /**
     * The settings by key; the map cannot be changed.
     *
     * @since 1.0.0
     */
    public val values: Map<String, String> = values.immutableMap()

    /**
     * [MessageType.Settings].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.Settings

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Settings && other.values == values

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = values.hashCode()

    /**
     * Shows the number of settings.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Settings(${values.size} settings)"
}
