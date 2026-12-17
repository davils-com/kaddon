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
 * The first message of an addon process: the version of the protocol it speaks and the token the server gave it.
 *
 * The server accepts it only with exactly [com.davils.kaddon.remote.Protocol.VERSION] and the token it expects,
 * compared in constant time, and answers with [Ready]; otherwise it answers with [Bye] and closes. The text form
 * shows the size of the token, never the token.
 *
 * @property protocol the version of the protocol, from 0 to [Limits.MAX_PROTOCOL].
 * @property token the token, from 1 to [Limits.MAX_TOKEN_BYTES] bytes.
 * @constructor Checks and creates the message.
 * @throws IllegalArgumentException if a field is out of its range.
 * @since 1.0.0
 */
public class Hello(public val protocol: Int, public val token: ByteString) : Message {
    init {
        require(protocol in 0..Limits.MAX_PROTOCOL) { "The version of the protocol is out of range" }
        require(token.size in 1..Limits.MAX_TOKEN_BYTES) { "The token has from 1 to ${Limits.MAX_TOKEN_BYTES} bytes" }
    }

    /**
     * [MessageType.Hello].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.Hello

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Hello && other.protocol == protocol && other.token == token

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(protocol, token).hashCode()

    /**
     * Shows the version of the protocol and the size of the token, never the token.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Hello(protocol=$protocol, token=${token.size} bytes)"
}
