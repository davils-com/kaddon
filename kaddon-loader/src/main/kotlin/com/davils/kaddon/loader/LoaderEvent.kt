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

package com.davils.kaddon.loader

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.core.addon.AddonId
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey

/**
 * What an [ArchiveLoader] and its class spaces publish on the event bus of the host, under [TOPIC]. An event names
 * ids, digests, counts and the kind of a failure; the name of a class comes from an addon and is shown only quoted
 * and escaped.
 *
 * @since 1.0.0
 */
public sealed interface LoaderEvent : Event {
    /**
     * An archive that was read was not loaded.
     *
     * @property digest the digest of the archive.
     * @property failure why.
     * @since 1.0.0
     */
    public class Refused internal constructor(
        public val digest: ArchiveDigest,
        public val failure: ArchiveLoadFailure,
    ) : LoaderEvent {
        /**
         * Compares the digest and the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Refused && other.digest == digest && other.failure == failure

        /**
         * Hashes the digest and the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(digest, failure).hashCode()

        /**
         * Shows the digest and the failure.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Refused(digest=$digest, failure=$failure)"
    }

    /**
     * A class space refused to load a class it may not see. A space publishes at most [Limits.MAX_DENIAL_EVENTS] of
     * these events and only counts every further denial, so that an addon cannot flood the event bus.
     *
     * @property addon the addon of the class space.
     * @property className the name of the class, quoted, escaped and shortened to [Limits.MAX_SHOWN_NAME_LENGTH] by
     *   `SafeText` of Kore.
     * @property denials how many classes the space denied so far, this one included.
     * @since 1.0.0
     */
    public class Denied internal constructor(
        public val addon: AddonId,
        public val className: String,
        public val denials: Long,
    ) : LoaderEvent {
        /**
         * Compares the addon, the className and the denials.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Denied && other.addon == addon && other.className == className && other.denials == denials

        /**
         * Hashes the addon, the className and the denials.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, className, denials).hashCode()

        /**
         * Shows the addon, the className and the denials.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Denied(addon=$addon, className=$className, denials=$denials)"
    }

    /**
     * A class space that was released became unreachable within [Timeouts.release].
     *
     * @property addon the addon of the class space.
     * @property digest the digest of its archive.
     * @since 1.0.0
     */
    public class Collected internal constructor(
        public val addon: AddonId,
        public val digest: ArchiveDigest,
    ) : LoaderEvent {
        /**
         * Compares the addon and the digest.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Collected && other.addon == addon && other.digest == digest

        /**
         * Hashes the addon and the digest.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, digest).hashCode()

        /**
         * Shows the addon and the digest.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Collected(addon=$addon, digest=$digest)"
    }

    /**
     * A class space that was released was still reachable when [Timeouts.release] ended: something still holds
     * one of its classes, one of their instances or the space itself, and the memory of the space is not given back.
     *
     * @property addon the addon of the class space.
     * @property digest the digest of its archive.
     * @since 1.0.0
     */
    public class Retained internal constructor(
        public val addon: AddonId,
        public val digest: ArchiveDigest,
    ) : LoaderEvent {
        /**
         * Compares the addon and the digest.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Retained && other.addon == addon && other.digest == digest

        /**
         * Hashes the addon and the digest.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, digest).hashCode()

        /**
         * Shows the addon and the digest.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Retained(addon=$addon, digest=$digest)"
    }

    /**
     * The topic of the events of loaders.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The key of the topic, `kaddon.loader`.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<LoaderEvent> = TopicKey("kaddon.loader")
    }
}
