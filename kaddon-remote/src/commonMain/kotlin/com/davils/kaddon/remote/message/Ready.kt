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
import com.davils.kore.core.version.SemanticVersion

/**
 * The answer of a server that accepted a [Hello]: the version of the protocol and the version of the server.
 *
 * @property protocol the version of the protocol, from 0 to [Limits.MAX_PROTOCOL].
 * @property version the version of the server, at most [Limits.MAX_VERSION_LENGTH] characters as text.
 * @constructor Checks and creates the message.
 * @throws IllegalArgumentException if a field is out of its range.
 * @since 1.0.0
 */
public class Ready(public val protocol: Int, public val version: SemanticVersion) : Message {
    init {
        require(protocol in 0..Limits.MAX_PROTOCOL) { "The version of the protocol is out of range" }
        require(version.toString().length <= Limits.MAX_VERSION_LENGTH) { "The version is too long" }
    }

    /**
     * [MessageType.Ready].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.Ready

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Ready && other.protocol == protocol && other.version == version

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(protocol, version).hashCode()

    /**
     * Shows both versions.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Ready(protocol=$protocol, version=$version)"
}
