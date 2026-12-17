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

package com.davils.kaddon.archive

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.reflect.KProperty0

/**
 * The limits an [ArchiveReader] reads an archive with, as [LimitsBuilder] describes them.
 *
 * Immutable and thread-safe.
 *
 * @property archiveBytes the most bytes of the archive.
 * @property entries the most entries of the archive, directories included.
 * @property entryBytes the most bytes of one entry once it is inflated.
 * @property totalBytes the most bytes of every entry together once they are inflated.
 * @property ratio the highest ratio of the inflated bytes to the bytes of the archive.
 * @property nameLength the longest name of an entry, in UTF-16 code units.
 * @property depth the most segments of the name of an entry.
 * @since 1.0.0
 */
public class ArchiveLimits internal constructor(
    public val archiveBytes: Int,
    public val entries: Int,
    public val entryBytes: Int,
    public val totalBytes: Int,
    public val ratio: Int,
    public val nameLength: Int,
    public val depth: Int,
) : Validatable {
    private val values: List<Int>
        get() = listOf(archiveBytes, entries, entryBytes, totalBytes, ratio, nameLength, depth)

    override fun ValidationScope.validate() {
        checkLimit(::archiveBytes, Limits.MAX_ARCHIVE_BYTES)
        checkLimit(::entries, Limits.MAX_ENTRIES)
        checkLimit(::entryBytes, Limits.MAX_ENTRY_BYTES)
        checkLimit(::totalBytes, Limits.MAX_TOTAL_BYTES)
        checkLimit(::ratio, Limits.MAX_RATIO)
        checkLimit(::nameLength, Limits.MAX_NAME_LENGTH)
        checkLimit(::depth, Limits.MAX_DEPTH)
    }

    /**
     * Compares every limit.
     *
     * @param other the object to compare with.
     * @return whether [other] has the same limits.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is ArchiveLimits && other.values == values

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
    override fun toString(): String = "ArchiveLimits(archiveBytes=$archiveBytes, entries=$entries, " +
        "entryBytes=$entryBytes, totalBytes=$totalBytes, ratio=$ratio, nameLength=$nameLength, depth=$depth)"

    /**
     * The default limits.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The limits of a [LimitsBuilder] that changes nothing.
         *
         * @since 1.0.0
         */
        public val DEFAULT: ArchiveLimits = ArchiveLimits(
            archiveBytes = LimitsBuilder.DEFAULT_ARCHIVE_BYTES,
            entries = LimitsBuilder.DEFAULT_ENTRIES,
            entryBytes = LimitsBuilder.DEFAULT_ENTRY_BYTES,
            totalBytes = LimitsBuilder.DEFAULT_TOTAL_BYTES,
            ratio = LimitsBuilder.DEFAULT_RATIO,
            nameLength = LimitsBuilder.DEFAULT_NAME_LENGTH,
            depth = LimitsBuilder.DEFAULT_DEPTH,
        )

        private fun ValidationScope.checkLimit(property: KProperty0<Int>, maximum: Int) {
            if (property.get() in 1..maximum) return
            fail(property, "must lie between 1 and $maximum", ViolationCodes.INVALID_LIMIT)
        }
    }
}
