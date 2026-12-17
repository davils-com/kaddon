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
import com.davils.kaddon.remote.channel.ChannelName
import kotlinx.io.bytestring.ByteString

/**
 * A notification of the addon process on a channel. The text form shows the size of the payload, never the
 * payload.
 *
 * @property channel the channel.
 * @property payload the notification as the codec of the channel encoded it, at most
 *   [Limits.MAX_PAYLOAD_BYTES].
 * @constructor Checks and creates the message.
 * @throws IllegalArgumentException if the payload is too large.
 * @since 1.0.0
 */
public class Notify(public val channel: ChannelName, public val payload: ByteString) : Message {
    init {
        require(payload.size <= Limits.MAX_PAYLOAD_BYTES) { "A payload has at most ${Limits.MAX_PAYLOAD_BYTES} bytes" }
    }

    /**
     * [MessageType.Notify].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.Notify

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Notify && other.channel == channel && other.payload == payload

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(channel, payload).hashCode()

    /**
     * Shows the channel and the size of the payload.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Notify(channel=$channel, payload=${payload.size} bytes)"
}
