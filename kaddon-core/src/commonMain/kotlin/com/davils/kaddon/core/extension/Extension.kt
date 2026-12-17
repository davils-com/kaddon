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

package com.davils.kaddon.core.extension

import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * One extension of an [ExtensionPoint], as [Extensions.values] lists it.
 *
 * Immutable; as thread-safe as [value].
 *
 * @param T the value.
 * @property addon the addon that extended the point.
 * @property value the value the addon contributed.
 * @property order the order the addon gave the extension; lower orders come first.
 * @property key the key the point derived from the value, or null when the point has no keys.
 * @since 1.0.0
 */
public class Extension<out T : Any> internal constructor(
    public val addon: AddonId,
    public val value: T,
    public val order: Int,
    public val key: String?,
) {
    private val parts: List<Any?> get() = listOf(addon, value, order, key)

    /**
     * Compares the addon, the value, the order and the key.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same extension.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Extension<*> && other.parts == parts

    /**
     * Hashes the addon, the value, the order and the key.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = parts.hashCode()

    /**
     * Shows the addon, the order and the escaped key, never the value.
     *
     * @return the extension as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Extension(addon=$addon, order=$order, key=${shownKey()})"

    @OptIn(DavilsInternal::class)
    private fun shownKey(): String {
        val found = key ?: return NO_KEY
        return SafeText.quoted(found)
    }

    private companion object {
        private const val NO_KEY: String = "none"
    }
}
