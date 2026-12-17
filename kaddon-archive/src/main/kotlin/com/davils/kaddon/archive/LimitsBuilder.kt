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

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder

/**
 * Describes the limits an [ArchiveReader] reads an archive with. Each limit lies between 1 and its hard maximum in
 * [Limits]; a value outside is reported with [ViolationCodes.INVALID_LIMIT].
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @constructor Starts from the defaults.
 * @since 1.0.0
 */
@DavilsDsl
public class LimitsBuilder : ValidatingBuilder<ArchiveLimits>() {
    override val subject: String get() = "limits"

    /**
     * The most bytes of the archive, at most [Limits.MAX_ARCHIVE_BYTES]; [DEFAULT_ARCHIVE_BYTES] by default.
     *
     * @since 1.0.0
     */
    public var archiveBytes: Int = DEFAULT_ARCHIVE_BYTES
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most entries of the archive, directories included, at most [Limits.MAX_ENTRIES]; [DEFAULT_ENTRIES] by
     * default.
     *
     * @since 1.0.0
     */
    public var entries: Int = DEFAULT_ENTRIES
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most bytes of one entry once it is inflated, at most [Limits.MAX_ENTRY_BYTES]; [DEFAULT_ENTRY_BYTES] by
     * default.
     *
     * @since 1.0.0
     */
    public var entryBytes: Int = DEFAULT_ENTRY_BYTES
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most bytes of every entry together once they are inflated, at most [Limits.MAX_TOTAL_BYTES];
     * [DEFAULT_TOTAL_BYTES] by default.
     *
     * @since 1.0.0
     */
    public var totalBytes: Int = DEFAULT_TOTAL_BYTES
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The highest ratio of the inflated bytes of the archive to its own bytes, at most [Limits.MAX_RATIO];
     * [DEFAULT_RATIO] by default.
     *
     * @since 1.0.0
     */
    public var ratio: Int = DEFAULT_RATIO
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The longest name of an entry, in UTF-16 code units, at most [Limits.MAX_NAME_LENGTH]; [DEFAULT_NAME_LENGTH]
     * by default.
     *
     * @since 1.0.0
     */
    public var nameLength: Int = DEFAULT_NAME_LENGTH
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most segments of the name of an entry, at most [Limits.MAX_DEPTH]; [DEFAULT_DEPTH] by default.
     *
     * @since 1.0.0
     */
    public var depth: Int = DEFAULT_DEPTH
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): ArchiveLimits = ArchiveLimits(
        archiveBytes = archiveBytes,
        entries = entries,
        entryBytes = entryBytes,
        totalBytes = totalBytes,
        ratio = ratio,
        nameLength = nameLength,
        depth = depth,
    )

    /**
     * The defaults of the limits.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default limit of the bytes of an archive, 64 MiB.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_ARCHIVE_BYTES: Int = 67_108_864

        /**
         * The default limit of the entries of an archive, 10 000.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_ENTRIES: Int = 10_000

        /**
         * The default limit of the inflated bytes of one entry, 64 MiB.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_ENTRY_BYTES: Int = 67_108_864

        /**
         * The default limit of the inflated bytes of every entry together, 256 MiB.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_TOTAL_BYTES: Int = 268_435_456

        /**
         * The default limit of the ratio of the inflated bytes to the bytes of the archive, 100.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_RATIO: Int = 100

        /**
         * The default limit of the length of the name of an entry, 512.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_NAME_LENGTH: Int = 512

        /**
         * The default limit of the segments of the name of an entry, 32.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_DEPTH: Int = 32
    }
}
