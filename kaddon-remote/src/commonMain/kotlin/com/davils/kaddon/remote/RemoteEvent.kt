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

package com.davils.kaddon.remote

import com.davils.kaddon.remote.message.ByeReason
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey

/**
 * What a session publishes on the event bus of its host, under [TOPIC]. An event names the role, kinds, numbers and
 * reasons, never text from the other side.
 *
 * @since 1.0.0
 */
public sealed interface RemoteEvent : Event {
    /**
     * The side of the session that published the event.
     *
     * @since 1.0.0
     */
    public val role: Role

    /**
     * The handshake succeeded and the session is open.
     *
     * @property role the side of the session.
     * @since 1.0.0
     */
    public class Opened internal constructor(override val role: Role) : RemoteEvent {
        /**
         * Compares the role.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Opened && other.role == role

        /**
         * Hashes the role.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = role.hashCode()

        /**
         * Shows the role.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Opened(role=$role)"
    }

    /**
     * The handshake failed: the other side speaks another version, presented a wrong token or did not answer in
     * time. The session closes.
     *
     * @property role the side of the session.
     * @property failure why.
     * @since 1.0.0
     */
    public class Refused internal constructor(override val role: Role, public val failure: ProtocolFailure) :
        RemoteEvent {
        /**
         * Compares the role and the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Refused && other.role == role && other.failure == failure

        /**
         * Hashes the role and the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(role, failure).hashCode()

        /**
         * Shows the role and the failure.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Refused(role=$role, failure=$failure)"
    }

    /**
     * The other side broke the protocol.
     *
     * @property role the side of the session.
     * @property failure how.
     * @property isClosing whether the session closes for it; a stray reply or an overflow under
     *   [com.davils.kaddon.remote.session.ViolationPolicy.Drop] is only counted.
     * @since 1.0.0
     */
    public class Violated internal constructor(
        override val role: Role,
        public val failure: ProtocolFailure,
        public val isClosing: Boolean,
    ) : RemoteEvent {
        /**
         * Compares the role, the failure and whether the session closes.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Violated && other.role == role && other.failure == failure && other.isClosing == isClosing

        /**
         * Hashes the role, the failure and whether the session closes.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(role, failure, isClosing).hashCode()

        /**
         * Shows the role, the failure and whether the session closes.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Violated(role=$role, failure=$failure, isClosing=$isClosing)"
    }

    /**
     * The session closed.
     *
     * @property role the side of the session.
     * @property reason why.
     * @property isRemote whether the other side ended it, with its `Bye` or by ending the connection.
     * @since 1.0.0
     */
    public class Closed internal constructor(
        override val role: Role,
        public val reason: ByeReason,
        public val isRemote: Boolean,
    ) : RemoteEvent {
        /**
         * Compares the role, the reason and the side that ended it.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Closed && other.role == role && other.reason == reason && other.isRemote == isRemote

        /**
         * Hashes the role, the reason and the side that ended it.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(role, reason, isRemote).hashCode()

        /**
         * Shows the role, the reason and the side that ended it.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Closed(role=$role, reason=$reason, isRemote=$isRemote)"
    }

    /**
     * The topic of the events of sessions.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The key of the topic, `kaddon.remote`.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<RemoteEvent> = TopicKey("kaddon.remote")
    }
}
