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

package com.davils.kaddon.remote.channel

import com.davils.kaddon.remote.Limits
import com.davils.kore.core.naming.NameRule
import com.davils.kore.core.naming.nameRule
import kotlin.jvm.JvmInline

private const val KIND: String = "channel name"

/**
 * The name of a channel: lower-case labels of letters, digits and single dashes, separated by dots, such as
 * `billing.invoices`, at most [Limits.MAX_CHANNEL_LENGTH] characters long.
 *
 * A name is checked in one pass, without a regular expression, and refused before a single character is looked at
 * when it is too long. A refused name is shown escaped and shortened in the message of the exception, so a name may
 * come from any origin.
 *
 * @property value the name.
 * @constructor Checks and wraps a name.
 * @throws IllegalArgumentException if [value] is no channel name.
 * @since 1.0.0
 */
@JvmInline
public value class ChannelName(public val value: String) {
    init {
        RULE.requireValid(text = value, kind = KIND)
    }

    /**
     * Returns the name itself.
     *
     * @return [value].
     * @since 1.0.0
     */
    override fun toString(): String = value

    /**
     * The rule of channel names.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The rule every channel name follows.
         *
         * @since 1.0.0
         */
        public val RULE: NameRule = nameRule {
            segmentSeparator = '.'
            minSegments = 1
            isStrict = true
            maxLength = Limits.MAX_CHANNEL_LENGTH
            example = "billing.invoices"
        }

        /**
         * Returns the name [text] holds, or `null` when it is no channel name.
         *
         * @param text the text, which may come from any origin.
         * @return the name, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): ChannelName? = RULE.validOrNull(text)?.let(::ChannelName)
    }
}
