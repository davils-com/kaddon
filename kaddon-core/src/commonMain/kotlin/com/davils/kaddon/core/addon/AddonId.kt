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

package com.davils.kaddon.core.addon

import com.davils.kaddon.core.Limits
import com.davils.kore.core.naming.NameRule
import com.davils.kore.core.naming.nameRule
import kotlin.jvm.JvmInline

private const val KIND: String = "addon id"

/**
 * The id of an addon: a reverse domain name of at least two parts, such as `com.acme.billing`, each part a lower-case
 * letter followed by lower-case letters, digits and single dashes, `[a-z][a-z0-9-]*(\.[a-z][a-z0-9-]*)+`, at most
 * [Limits.MAX_ID_LENGTH] characters long.
 *
 * An id is unique within a host. It is checked in one pass, without a regular expression, and refused before a
 * single character is looked at when it is too long. A refused id is shown escaped and shortened in the message of
 * the exception, so an id may come from any origin, such as the manifest of an archive.
 *
 * @property value the id.
 * @constructor Checks and wraps an id.
 * @throws IllegalArgumentException if [value] is no addon id.
 * @since 1.0.0
 */
@JvmInline
public value class AddonId(public val value: String) : Comparable<AddonId> {
    init {
        RULE.requireValid(text = value, kind = KIND)
    }

    /**
     * Compares the ids by their text.
     *
     * @param other the id to compare with.
     * @return a negative number, zero or a positive number as this id sorts before, with or after [other].
     * @since 1.0.0
     */
    override fun compareTo(other: AddonId): Int = value.compareTo(other.value)

    /**
     * Returns the id itself.
     *
     * @return [value].
     * @since 1.0.0
     */
    override fun toString(): String = value

    /**
     * The rule of addon ids.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The rule every addon id follows, for a validation that reports a violation instead of throwing, such as
         * `name(::id, text, AddonId.RULE, "addon id")` of Kore.
         *
         * @since 1.0.0
         */
        public val RULE: NameRule = nameRule {
            segmentSeparator = '.'
            minSegments = 2
            isStrict = true
            maxLength = Limits.MAX_ID_LENGTH
            example = "com.acme.billing"
        }

        /**
         * Returns the id [text] names, or `null` when it is no addon id.
         *
         * @param text the text, which may come from any origin.
         * @return the id, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): AddonId? = RULE.validOrNull(text)?.let(::AddonId)
    }
}
