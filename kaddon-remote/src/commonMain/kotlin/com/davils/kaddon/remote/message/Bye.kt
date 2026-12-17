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
 * The last message of either side before it closes the connection.
 *
 * @property reason why the session ends.
 * @constructor Checks and creates the message.
 * @since 1.0.0
 */
public class Bye(public val reason: ByeReason) : Message {
    /**
     * [MessageType.Bye].
     *
     * @since 1.0.0
     */
    override val type: MessageType get() = MessageType.Bye

    /**
     * Compares every field.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same message.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Bye && other.reason == reason

    /**
     * Hashes every field.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = reason.hashCode()

    /**
     * Shows the reason.
     *
     * @return the message as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Bye(reason=$reason)"
}
