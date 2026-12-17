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

package com.davils.kaddon.core

import com.davils.kaddon.core.addon.AddonId
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey

/**
 * What a host publishes about itself on its event bus, under [TOPIC].
 *
 * @since 1.0.0
 */
public sealed interface HostEvent : Event {
    /**
     * The host the event is about.
     *
     * @since 1.0.0
     */
    public val host: HostIdentity

    /**
     * Every installed addon started and the host runs.
     *
     * @property host the host.
     * @property addons the ids of the addons, in the order they started.
     * @since 1.0.0
     */
    public class Started(override val host: HostIdentity, public val addons: List<AddonId>) : HostEvent {
        /**
         * Compares the host and the addons.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Started && other.host == host && other.addons == addons

        /**
         * Hashes the host and the addons.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, addons).hashCode()

        /**
         * Shows the host and the addons.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Started(host=$host, addons=$addons)"
    }

    /**
     * The start of the host failed.
     *
     * @property host the host.
     * @property failure why it failed.
     * @since 1.0.0
     */
    public class StartFailed(override val host: HostIdentity, public val failure: StartFailure) : HostEvent {
        /**
         * Compares the host and the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is StartFailed && other.host == host && other.failure == failure

        /**
         * Hashes the host and the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, failure).hashCode()

        /**
         * Shows the host and the failure.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "StartFailed(host=$host, failure=$failure)"
    }

    /**
     * The shutdown of the host began.
     *
     * @property host the host.
     * @since 1.0.0
     */
    public class Stopping(override val host: HostIdentity) : HostEvent {
        /**
         * Compares the host.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Stopping && other.host == host

        /**
         * Hashes the host.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = host.hashCode()

        /**
         * Shows the host.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Stopping(host=$host)"
    }

    /**
     * Every addon of the host stopped and every origin was released.
     *
     * @property host the host.
     * @since 1.0.0
     */
    public class Stopped(override val host: HostIdentity) : HostEvent {
        /**
         * Compares the host.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Stopped && other.host == host

        /**
         * Hashes the host.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = host.hashCode()

        /**
         * Shows the host.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Stopped(host=$host)"
    }

    /**
     * The topic of the events of hosts.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The key of the topic, `kaddon.host`.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<HostEvent> = TopicKey("kaddon.host")
    }
}
