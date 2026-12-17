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

package com.davils.kaddon.core

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

/**
 * The limits of a host, as [LimitsBuilder] describes them.
 *
 * Immutable and thread-safe.
 *
 * @property addons the most addons the host holds at a time.
 * @property interceptors the most interceptors one pipeline runs.
 * @property extensions the most extensions one extension point holds.
 * @since 1.0.0
 */
public class HostLimits internal constructor(
    public val addons: Int,
    public val interceptors: Int,
    public val extensions: Int,
) : Validatable {
    private val values: List<Int> get() = listOf(addons, interceptors, extensions)

    override fun ValidationScope.validate() {
        if (addons !in 1..Limits.MAX_ADDONS) fail(::addons, messageOf(Limits.MAX_ADDONS), ViolationCodes.INVALID_LIMIT)
        if (interceptors !in 1..Limits.MAX_INTERCEPTORS) {
            fail(::interceptors, messageOf(Limits.MAX_INTERCEPTORS), ViolationCodes.INVALID_LIMIT)
        }
        if (extensions in 1..Limits.MAX_EXTENSIONS) return
        fail(::extensions, messageOf(Limits.MAX_EXTENSIONS), ViolationCodes.INVALID_LIMIT)
    }

    /**
     * Compares every limit.
     *
     * @param other the object to compare with.
     * @return whether [other] has the same limits.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is HostLimits && other.values == values

    /**
     * Hashes every limit.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = values.hashCode()

    /**
     * Shows every limit.
     *
     * @return the limits as text.
     * @since 1.0.0
     */
    override fun toString(): String = "HostLimits(addons=$addons, interceptors=$interceptors, extensions=$extensions)"

    private companion object {
        private fun messageOf(maximum: Int): String = "must lie between 1 and $maximum"
    }
}
