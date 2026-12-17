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

/**
 * The hard limits of reading and verifying an addon archive, checked before any work that grows with them. The limits
 * an [ArchiveReader] reads with, described by [LimitsBuilder], lie between 1 and these maxima.
 *
 * @since 1.0.0
 */
public object Limits {
    /**
     * The most bytes of an archive: 1 GiB.
     *
     * @since 1.0.0
     */
    public const val MAX_ARCHIVE_BYTES: Int = 1_073_741_824

    /**
     * The most entries of an archive, directories included.
     *
     * @since 1.0.0
     */
    public const val MAX_ENTRIES: Int = 65_535

    /**
     * The most bytes of one entry once it is inflated: 1 GiB.
     *
     * @since 1.0.0
     */
    public const val MAX_ENTRY_BYTES: Int = 1_073_741_824

    /**
     * The most bytes of every entry of an archive together once they are inflated: 1 GiB.
     *
     * @since 1.0.0
     */
    public const val MAX_TOTAL_BYTES: Int = 1_073_741_824

    /**
     * The highest ratio of the inflated bytes of an archive to its own bytes.
     *
     * @since 1.0.0
     */
    public const val MAX_RATIO: Int = 1_000

    /**
     * The longest name of an entry, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_NAME_LENGTH: Int = 1_024

    /**
     * The most segments of the name of an entry, such as 3 for `com/acme/Billing.class`.
     *
     * @since 1.0.0
     */
    public const val MAX_DEPTH: Int = 64

    /**
     * The most signers of one archive that a [com.davils.kaddon.archive.verification.SignedArchiveVerifier] reads.
     *
     * @since 1.0.0
     */
    public const val MAX_SIGNERS: Int = 8

    /**
     * The longest reason of [com.davils.kaddon.archive.verification.ArchiveVerifiers.unverified], in UTF-16 code
     * units.
     *
     * @since 1.0.0
     */
    public const val MAX_REASON_LENGTH: Int = 256

    /**
     * The most UTF-16 code units of the escaped name of a refused entry that a failure shows.
     *
     * @since 1.0.0
     */
    public const val MAX_SHOWN_NAME_LENGTH: Int = 128
}
