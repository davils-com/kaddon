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

package com.davils.kaddon.remote.session

import com.davils.krypt.core.encoding.Hex
import kotlinx.io.bytestring.ByteString

/**
 * An archive an addon process received from its server, put together from its parts and checked against its digest.
 *
 * The digest only proves that the bytes arrived as the server sent them. The client still verifies the archive with the
 * verifier of its own configuration, at least by pinning it to [digest], before it loads a class of it.
 *
 * @property bytes the bytes of the archive.
 * @property digest the SHA-256 digest of [bytes], [com.davils.kaddon.remote.Limits.DIGEST_BYTES] bytes.
 * @since 1.0.0
 */
public class ReceivedArchive internal constructor(
    public val bytes: ByteString,
    public val digest: ByteString,
) {
    /**
     * Compares the bytes.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same archive.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is ReceivedArchive && other.digest == digest && other.bytes == bytes

    /**
     * Hashes the digest.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(digest, bytes).hashCode()

    /**
     * Shows the size and the digest.
     *
     * @return the archive as text.
     * @since 1.0.0
     */
    override fun toString(): String = "ReceivedArchive(bytes=${bytes.size}, digest=sha256:${Hex.encode(digest)})"
}
