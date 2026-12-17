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
 * The addon process could not answer the [Call] or the [Health] of the same id. It names a code of a closed set,
 * never a message or a stack trace.
 *
 * @property id the id of the call or the health check, positive.
 * @property code why.
 * @constructor Checks and creates the message.
 * @throws IllegalArgumentException if [id] is not positive.
 * @since 1.0.0
 */
public class Fault(public val id: Long, public val code: FaultCode) : Message {
    init {
        require(id > 0L) { "The id of a message is positive" }
    }

    /**
     * [MessageType.Fault].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.Fault

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Fault && other.id == id && other.code == code

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(id, code).hashCode()

    /**
     * Shows the id and the code.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Fault(id=$id, code=$code)"
}
