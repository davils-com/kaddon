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

package com.davils.kaddon.core.service

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.addon.AddonId
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey

/**
 * What a host publishes about the services it hands its addons, on its event bus under [TOPIC]. An event names the
 * addon, the service and the capability, never an instance.
 *
 * @since 1.0.0
 */
public sealed interface ServiceEvent : Event {
    /**
     * The host the event is about.
     *
     * @since 1.0.0
     */
    public val host: HostIdentity

    /**
     * An addon looked up a service it does not hold the capability of.
     *
     * @property host the host.
     * @property addon the addon.
     * @property service the name of the service.
     * @property capability the capability the addon lacks.
     * @since 1.0.0
     */
    public class Denied(
        override val host: HostIdentity,
        public val addon: AddonId,
        public val service: String,
        public val capability: Capability,
    ) : ServiceEvent {
        private val parts: List<Any> get() = listOf(host, addon, service, capability)

        /**
         * Compares the host, the addon, the service and the capability.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Denied && other.parts == parts

        /**
         * Hashes the host, the addon, the service and the capability.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = parts.hashCode()

        /**
         * Shows the host, the addon, the service and the capability.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Denied(host=$host, addon=$addon, service=$service, capability=$capability)"
    }

    /**
     * The topic of the events.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The topic `kaddon.service`.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<ServiceEvent> = TopicKey("kaddon.service")
    }
}
