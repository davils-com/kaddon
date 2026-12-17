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

package com.davils.kaddon.process.server

import com.davils.kaddon.core.addon.AddonId
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey

/**
 * What happens to the processes of the addons of a [ProcessIsolation], published on the event bus of its host under
 * [TOPIC]. The sessions publish their own events under `com.davils.kaddon.remote.RemoteEvent.TOPIC`.
 *
 * @since 1.0.0
 */
public sealed interface ProcessEvent : Event {
    /**
     * The addon the process runs.
     *
     * @since 1.0.0
     */
    public val addon: AddonId

    /**
     * A process of [addon] connected, received its archive and started the addon. After a restart the proxy addon
     * then recovers and the host publishes [com.davils.kaddon.core.addon.AddonEvent.Recovered].
     *
     * @property restarts how many times the process of the addon was restarted before, 0 for the first.
     * @since 1.0.0
     */
    public class Started internal constructor(override val addon: AddonId, public val restarts: Int) : ProcessEvent {
        /**
         * Compares the addon and the number of restarts.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Started && other.addon == addon && other.restarts == restarts

        /**
         * Hashes the addon and the number of restarts.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, restarts).hashCode()

        /**
         * Shows the addon and the number of restarts.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Started(addon=$addon, restarts=$restarts)"
    }

    /**
     * A process of [addon] was lost or a restart failed; the restart policy decides what follows.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class Lost internal constructor(override val addon: AddonId, public val failure: ProcessFailure) :
        ProcessEvent {
        /**
         * Compares the addon and the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Lost && other.addon == addon && other.failure == failure

        /**
         * Hashes the addon and the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, failure).hashCode()

        /**
         * Shows the addon and the failure.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Lost(addon=$addon, failure=$failure)"
    }

    /**
     * The restart policy gave [addon] up; it stays failed until it is unloaded.
     *
     * @property failure the last failure.
     * @since 1.0.0
     */
    public class GaveUp internal constructor(override val addon: AddonId, public val failure: ProcessFailure) :
        ProcessEvent {
        /**
         * Compares the addon and the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is GaveUp && other.addon == addon && other.failure == failure

        /**
         * Hashes the addon and the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, failure).hashCode()

        /**
         * Shows the addon and the failure.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "GaveUp(addon=$addon, failure=$failure)"
    }

    /**
     * The topics of process isolation.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The topic of every process event.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<ProcessEvent> = TopicKey("kaddon.process.server")
    }
}
