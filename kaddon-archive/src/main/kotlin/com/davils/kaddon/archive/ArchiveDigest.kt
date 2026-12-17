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

import com.davils.kore.core.outcome.getOrNull
import com.davils.krypt.core.encoding.Hex
import kotlinx.io.bytestring.ByteString

/**
 * The SHA-256 digest of every byte of an addon archive, the identity the archive is pinned and reported by.
 *
 * Immutable and thread-safe.
 *
 * @property bytes the 32 bytes of the digest.
 * @since 1.0.0
 */
public class ArchiveDigest private constructor(public val bytes: ByteString) {
    /**
     * The digest in lower case hexadecimal, 64 characters.
     *
     * @since 1.0.0
     */
    public val hex: String get() = Hex.encode(bytes)

    /**
     * Compares the bytes.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same digest.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is ArchiveDigest && other.bytes == bytes

    /**
     * Hashes the bytes.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = bytes.hashCode()

    /**
     * Shows the digest, such as `sha256:9f86…`.
     *
     * @return the digest as text.
     * @since 1.0.0
     */
    override fun toString(): String = "sha256:$hex"

    /**
     * Creating digests.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The number of bytes of a digest, 32.
         *
         * @since 1.0.0
         */
        public const val SIZE: Int = 32

        /**
         * Returns the digest of [bytes], which are the 32 bytes of a SHA-256 digest.
         *
         * @param bytes the bytes of the digest.
         * @return the digest.
         * @throws IllegalArgumentException if [bytes] are not [SIZE] bytes.
         * @since 1.0.0
         */
        public fun of(bytes: ByteString): ArchiveDigest {
            require(bytes.size == SIZE) { "A digest of an archive has 32 bytes" }
            return ArchiveDigest(bytes)
        }

        /**
         * Reads a digest from [text], 64 hexadecimal digits in upper or lower case, such as a digest the application
         * pins in its settings.
         *
         * @param text the text.
         * @return the digest, or `null` if [text] is no such digest.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): ArchiveDigest? {
            val candidate = text.takeIf { found -> found.length == SIZE * 2 } ?: return null
            val decoded = Hex.decode(candidate)
            return decoded.getOrNull()?.let(::ArchiveDigest)
        }
    }
}
