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

package com.davils.kaddon.core.addon

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.internal.nameOf
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey
import kotlin.reflect.KClass

/**
 * What a host publishes about its addons on its event bus, under [TOPIC]. An event names ids, states and the class of
 * a cause, never a configuration, a setting or the message of an exception.
 *
 * @since 1.0.0
 */
public sealed interface AddonEvent : Event {
    /**
     * The host the event is about.
     *
     * @since 1.0.0
     */
    public val host: HostIdentity

    /**
     * The addon the event is about.
     *
     * @since 1.0.0
     */
    public val addon: AddonId

    /**
     * The addon was installed or loaded and its setup recorded; it has not started yet.
     *
     * @property host the host.
     * @property addon the addon.
     * @since 1.0.0
     */
    public class Loaded(override val host: HostIdentity, override val addon: AddonId) : AddonEvent {
        /**
         * Compares the host and the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Loaded && other.host == host && other.addon == addon

        /**
         * Hashes the host and the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, addon).hashCode()

        /**
         * Shows the host and the addon.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Loaded(host=$host, addon=$addon)"
    }

    /**
     * The addon started and runs.
     *
     * @property host the host.
     * @property addon the addon.
     * @since 1.0.0
     */
    public class Started(override val host: HostIdentity, override val addon: AddonId) : AddonEvent {
        /**
         * Compares the host and the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Started && other.host == host && other.addon == addon

        /**
         * Hashes the host and the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, addon).hashCode()

        /**
         * Shows the host and the addon.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Started(host=$host, addon=$addon)"
    }

    /**
     * The start of the addon, or the work after it, failed or ran out of time; it was withdrawn.
     *
     * @property host the host.
     * @property addon the addon.
     * @since 1.0.0
     */
    public class StartFailed(override val host: HostIdentity, override val addon: AddonId) : AddonEvent {
        /**
         * Compares the host and the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is StartFailed && other.host == host && other.addon == addon

        /**
         * Hashes the host and the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, addon).hashCode()

        /**
         * Shows the host and the addon.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "StartFailed(host=$host, addon=$addon)"
    }

    /**
     * A coroutine in the scope of the addon failed while it ran; the addon is [AddonState.Failed] until it
     * [recovers][AddonContext.recovered], and the host and the other addons keep running.
     *
     * @property host the host.
     * @property addon the addon.
     * @property cause the class of what the coroutine threw; its message is never kept.
     * @since 1.0.0
     */
    public class Failed(
        override val host: HostIdentity,
        override val addon: AddonId,
        public val cause: KClass<out Throwable>,
    ) : AddonEvent {
        /**
         * Compares the host, the addon and the cause.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Failed && other.host == host && other.addon == addon && other.cause == cause

        /**
         * Hashes the host, the addon and the cause.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, addon, cause).hashCode()

        /**
         * Shows the host, the addon and the class of the cause.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Failed(host=$host, addon=$addon, cause=${nameOf(cause)})"
    }

    /**
     * The addon recovered from a failure while it ran through [AddonContext.recovered]; it is [AddonState.Running]
     * again.
     *
     * @property host the host.
     * @property addon the addon.
     * @since 1.0.0
     */
    public class Recovered(override val host: HostIdentity, override val addon: AddonId) : AddonEvent {
        /**
         * Compares the host and the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Recovered && other.host == host && other.addon == addon

        /**
         * Hashes the host and the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, addon).hashCode()

        /**
         * Shows the host and the addon.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Recovered(host=$host, addon=$addon)"
    }

    /**
     * The addon is being stopped.
     *
     * @property host the host.
     * @property addon the addon.
     * @since 1.0.0
     */
    public class Stopping(override val host: HostIdentity, override val addon: AddonId) : AddonEvent {
        /**
         * Compares the host and the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Stopping && other.host == host && other.addon == addon

        /**
         * Hashes the host and the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, addon).hashCode()

        /**
         * Shows the host and the addon.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Stopping(host=$host, addon=$addon)"
    }

    /**
     * The addon stopped and its scope was cancelled.
     *
     * @property host the host.
     * @property addon the addon.
     * @property isClean whether its stop ended in time and without a failure.
     * @since 1.0.0
     */
    public class Stopped(
        override val host: HostIdentity,
        override val addon: AddonId,
        public val isClean: Boolean,
    ) : AddonEvent {
        /**
         * Compares the host, the addon and whether the stop was clean.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Stopped && other.host == host && other.addon == addon && other.isClean == isClean

        /**
         * Hashes the host, the addon and whether the stop was clean.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, addon, isClean).hashCode()

        /**
         * Shows the host, the addon and whether the stop was clean.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Stopped(host=$host, addon=$addon, isClean=$isClean)"
    }

    /**
     * The addon was unloaded: it was withdrawn and its origin released.
     *
     * @property host the host.
     * @property addon the addon.
     * @since 1.0.0
     */
    public class Unloaded(override val host: HostIdentity, override val addon: AddonId) : AddonEvent {
        /**
         * Compares the host and the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Unloaded && other.host == host && other.addon == addon

        /**
         * Hashes the host and the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(host, addon).hashCode()

        /**
         * Shows the host and the addon.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Unloaded(host=$host, addon=$addon)"
    }

    /**
     * The topic of the events of addons.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The key of the topic, `kaddon.addon`.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<AddonEvent> = TopicKey("kaddon.addon")
    }
}
