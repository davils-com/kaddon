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

package com.davils.kaddon.manifest

import com.davils.kaddon.manifest.internal.isDisplayText
import com.davils.kaddon.manifest.internal.isUrl
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

/**
 * The vendor of an addon, validated with the manifest that names it.
 *
 * Immutable and thread-safe.
 *
 * @property name the name of the vendor, at most [Limits.MAX_NAME_LENGTH] characters that are shown as they are.
 * @property url the `https` address of the vendor, at most [Limits.MAX_URL_LENGTH] visible ASCII characters, or
 *   `null`.
 * @since 1.0.0
 */
public class Vendor internal constructor(public val name: String, public val url: String?) : Validatable {
    override fun ValidationScope.validate() {
        if (!isDisplayText(name, Limits.MAX_NAME_LENGTH)) fail(::name, NAME_MESSAGE, ViolationCodes.INVALID_TEXT)
        if (url == null || isUrl(url)) return
        fail(::url, URL_MESSAGE, ViolationCodes.INVALID_URL)
    }

    /**
     * Compares the name and the address.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same vendor.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Vendor && other.name == name && other.url == url

    /**
     * Hashes the name and the address.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(name, url).hashCode()

    /**
     * Shows the name, escaped.
     *
     * @return the vendor as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Vendor(${SafeText.quoted(name)})"

    private companion object {
        private const val NAME_MESSAGE: String = "must be a text of at most ${Limits.MAX_NAME_LENGTH} characters " +
            "that are shown as they are"

        private const val URL_MESSAGE: String = "must be an https address of at most ${Limits.MAX_URL_LENGTH} " +
            "visible ASCII characters"
    }
}
