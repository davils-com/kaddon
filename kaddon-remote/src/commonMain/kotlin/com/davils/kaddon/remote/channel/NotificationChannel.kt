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

package com.davils.kaddon.remote.channel

/**
 * A channel on which the addon process publishes notifications and the server collects them: a name and the codec of
 * the notifications.
 *
 * @param T the type of the notifications.
 * @property name the name of the channel.
 * @property codec the codec of the notifications.
 * @constructor Creates the channel.
 * @since 1.0.0
 */
public class NotificationChannel<T>(public val name: ChannelName, public val codec: RemoteCodec<T>) {
    /**
     * Compares the name and the codec.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same channel.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is NotificationChannel<*> && other.name == name && other.codec == codec

    /**
     * Hashes the name and the codec.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(name, codec).hashCode()

    /**
     * Shows the name.
     *
     * @return the channel as text.
     * @since 1.0.0
     */
    override fun toString(): String = "NotificationChannel($name)"
}
