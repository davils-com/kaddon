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

import com.davils.kaddon.core.health.HealthStatus

/**
 * The health of the addon, the answer to the [Health] of the same id.
 *
 * @property id the id of the [Health], positive.
 * @property status the health.
 * @constructor Checks and creates the message.
 * @throws IllegalArgumentException if [id] is not positive.
 * @since 1.0.0
 */
public class HealthReply(public val id: Long, public val status: HealthStatus) : Message {
    init {
        require(id > 0L) { "The id of a message is positive" }
    }

    /**
     * [MessageType.HealthReply].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.HealthReply

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is HealthReply && other.id == id && other.status == status

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(id, status).hashCode()

    /**
     * Shows the id and the health.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String = "HealthReply(id=$id, status=$status)"
}
