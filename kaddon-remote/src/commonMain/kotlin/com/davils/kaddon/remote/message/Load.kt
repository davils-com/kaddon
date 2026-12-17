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

package com.davils.kaddon.remote.message

import com.davils.kaddon.remote.Limits
import kotlinx.io.bytestring.ByteString

/**
 * One part of the archive a server sends to an addon process, which puts the parts together in order and checks the
 * digest at the end. The text form shows the numbers of the part and the size of its bytes.
 *
 * @property part the number of the part, from 0 to [total] - 1.
 * @property total the number of parts, from 1 to [Limits.MAX_PARTS].
 * @property digest the SHA-256 digest of the whole archive, [Limits.DIGEST_BYTES] bytes.
 * @property bytes the bytes of the part, from 1 to [Limits.MAX_PART_BYTES].
 * @constructor Checks and creates the message.
 * @throws IllegalArgumentException if a field is out of its range.
 * @since 1.0.0
 */
public class Load(
    public val part: Int,
    public val total: Int,
    public val digest: ByteString,
    public val bytes: ByteString,
) : Message {
    init {
        require(total in 1..Limits.MAX_PARTS) { "The number of parts is out of range" }
        require(part in 0..<total) { "The number of the part is out of range" }
        require(digest.size == Limits.DIGEST_BYTES) { "The digest has ${Limits.DIGEST_BYTES} bytes" }
        require(bytes.size in 1..Limits.MAX_PART_BYTES) { "A part has from 1 to ${Limits.MAX_PART_BYTES} bytes" }
    }

    /**
     * [MessageType.Load].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.Load

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is Load && other.part == part && other.total == total && other.digest == digest && other.bytes == bytes

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(part, total, digest, bytes).hashCode()

    /**
     * Shows the numbers of the part and the size of its bytes.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Load(part=$part, total=$total, bytes=${bytes.size})"
}
