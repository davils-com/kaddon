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
import com.davils.kaddon.remote.internal.isName
import com.davils.kaddon.remote.internal.isText
import com.davils.kaddon.remote.internal.isTextMap
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableMap
import com.davils.kore.core.text.SafeText
import com.davils.kore.kheck.LogLevel

/**
 * A log record of the addon process, which a server takes at a bounded rate. Every text comes from the addon
 * process: the text form shows the logger escaped and shortened by `SafeText` of Kore, and only the length of the
 * message and the number of fields.
 *
 * @property level the level, any but [LogLevel.Off].
 * @property logger the name of the logger, from 1 to [Limits.MAX_LOGGER_LENGTH] UTF-16 code units.
 * @property message the message, at most [Limits.MAX_LOG_MESSAGE_LENGTH] UTF-16 code units.
 * @constructor Checks the record and copies its fields.
 * @param fields the fields by name, at most [Limits.MAX_LOG_FIELDS], each name from 1 to
 *   [Limits.MAX_LOG_FIELD_NAME_LENGTH] and each value at most [Limits.MAX_LOG_FIELD_VALUE_LENGTH] UTF-16 code units.
 *   No text holds a lone surrogate.
 * @throws IllegalArgumentException if the level is [LogLevel.Off] or a text breaks its limits.
 * @since 1.0.0
 */
public class Log(
    public val level: LogLevel,
    public val logger: String,
    public val message: String,
    fields: Map<String, String>,
) : Message {
    init {
        require(level != LogLevel.Off) { "A record has a level other than Off" }
        require(isName(logger, Limits.MAX_LOGGER_LENGTH)) { "The logger is empty, too long or holds a lone surrogate" }
        require(isText(message, Limits.MAX_LOG_MESSAGE_LENGTH)) { "The message is too long or holds a lone surrogate" }
        require(fields.size <= Limits.MAX_LOG_FIELDS) { "A record has at most ${Limits.MAX_LOG_FIELDS} fields" }
        val isValid = isTextMap(
            values = fields,
            maxKeyLength = Limits.MAX_LOG_FIELD_NAME_LENGTH,
            maxValueLength = Limits.MAX_LOG_FIELD_VALUE_LENGTH,
        )
        require(isValid) { "A field is too long or holds a lone surrogate" }
    }

    /**
     * The fields by name; the map cannot be changed.
     *
     * @since 1.0.0
     */
    public val fields: Map<String, String> = fields.immutableMap()

    /**
     * [MessageType.Log].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.Log

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Log &&
        other.level == level &&
        other.logger == logger &&
        other.message == message &&
        other.fields == fields

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(level, logger, message, fields).hashCode()

    /**
     * Shows the level, the escaped logger, the length of the message and the number of fields.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "Log(level=$level, logger=${SafeText.quoted(logger)}, message=${message.length} chars, fields=${fields.size})"
}
