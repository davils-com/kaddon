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

package com.davils.kaddon.archive.verification

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableSet

/**
 * The digests of the archives the application pins, for a [DigestPinning].
 *
 * @since 1.0.0
 */
public fun interface DigestAllowlist {
    /**
     * Tells whether [digest] is pinned.
     *
     * @param digest the digest of an archive.
     * @return whether the archive may be loaded.
     * @since 1.0.0
     */
    public suspend fun contains(digest: ArchiveDigest): Boolean

    /**
     * Creating fixed allowlists.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * Returns the allowlist of the fixed [digests].
         *
         * @param digests the pinned digests, copied.
         * @return the allowlist.
         * @since 1.0.0
         */
        public fun of(digests: Set<ArchiveDigest>): DigestAllowlist {
            val copied = digests.immutableSet()
            return DigestAllowlist { digest -> digest in copied }
        }
    }
}
