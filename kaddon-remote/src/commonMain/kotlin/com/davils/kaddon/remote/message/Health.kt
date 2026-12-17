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

/**
 * The server asks for the health of the addon; the addon process answers with [HealthReply] or [Fault] under the
 * same id.
 *
 * @property id the id, positive and unique among the requests of the server.
 * @constructor Checks and creates the message.
 * @throws IllegalArgumentException if [id] is not positive.
 * @since 1.0.0
 */
public class Health(public val id: Long) : Message {
    init {
        require(id > 0L) { "The id of a message is positive" }
    }

    /**
     * [MessageType.Health].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.Health

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Health && other.id == id

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = id.hashCode()

    /**
     * Shows the id.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Health(id=$id)"
}
