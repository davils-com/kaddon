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

package com.davils.kaddon.core.service

import com.davils.kaddon.core.internal.DOTTED_NAME
import kotlin.jvm.JvmInline

/**
 * A capability an addon declares it uses with [com.davils.kaddon.core.addon.AddonSetup.uses] and a [GrantPolicy] grants
 * it, such as `storage.read`. A [HostService] is handed only to an addon that holds its capability.
 *
 * @property name lower-case labels of letters, digits and single dashes, separated by dots, of at most
 *   [com.davils.kaddon.core.Limits.MAX_NAME_LENGTH] characters.
 * @throws IllegalArgumentException when [name] is not such a name; the message shows it escaped.
 * @since 1.0.0
 */
@JvmInline
public value class Capability(public val name: String) {
    init {
        DOTTED_NAME.requireValid(text = name, kind = KIND)
    }

    /**
     * Shows the name.
     *
     * @return the name.
     * @since 1.0.0
     */
    override fun toString(): String = name

    /**
     * Reads capabilities from text of any origin.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val KIND: String = "capability"

        /**
         * Returns the capability [text] names, or `null` when it is no capability, without throwing.
         *
         * @param text the text, which may come from any origin, such as the manifest of an archive.
         * @return the capability, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): Capability? = DOTTED_NAME.validOrNull(text)?.let(::Capability)
    }
}
