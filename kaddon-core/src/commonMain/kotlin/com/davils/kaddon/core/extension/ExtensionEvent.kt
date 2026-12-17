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

package com.davils.kaddon.core.extension

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.addon.AddonId
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey

/**
 * What a host publishes about the extensions of its points while it runs, on its event bus under [TOPIC]: an
 * extension became visible on its point or was withdrawn from it, because an addon was loaded or unloaded. An event
 * names the point and the addon, never a value or a key.
 *
 * @since 1.0.0
 */
public sealed interface ExtensionEvent : Event {
    /**
     * The host the event is about.
     *
     * @since 1.0.0
     */
    public val host: HostIdentity

    /**
     * The name of the point.
     *
     * @since 1.0.0
     */
    public val point: String

    /**
     * The addon that contributed the extension.
     *
     * @since 1.0.0
     */
    public val addon: AddonId

    /**
     * The extension became visible on its point.
     *
     * @property host the host.
     * @property point the name of the point.
     * @property addon the addon that contributed the extension.
     * @since 1.0.0
     */
    public class Added(
        override val host: HostIdentity,
        override val point: String,
        override val addon: AddonId,
    ) : ExtensionEvent {
        /**
         * Compares the host, the point and the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Added && other.host == host && other.point == point && other.addon == addon

        /**
         * Hashes the host, the point and the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, point, addon).hashCode()

        /**
         * Shows the host, the point and the addon.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Added(host=$host, point=$point, addon=$addon)"
    }

    /**
     * The extension was withdrawn from its point.
     *
     * @property host the host.
     * @property point the name of the point.
     * @property addon the addon that contributed the extension.
     * @since 1.0.0
     */
    public class Removed(
        override val host: HostIdentity,
        override val point: String,
        override val addon: AddonId,
    ) : ExtensionEvent {
        /**
         * Compares the host, the point and the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Removed && other.host == host && other.point == point && other.addon == addon

        /**
         * Hashes the host, the point and the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, point, addon).hashCode()

        /**
         * Shows the host, the point and the addon.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Removed(host=$host, point=$point, addon=$addon)"
    }

    /**
     * The topic of the events.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The topic `kaddon.extension`.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<ExtensionEvent> = TopicKey("kaddon.extension")
    }
}
