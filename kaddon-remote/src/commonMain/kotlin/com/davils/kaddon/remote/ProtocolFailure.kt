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

import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.MessageType

/**
 * Why the protocol refused what the other side sent, or why a session ended a wait. A failure holds numbers, kinds
 * and names this library chose, never text from the other side.
 *
 * @since 1.0.0
 */
public sealed interface ProtocolFailure {
    /**
     * A frame announced more than [Limits.MAX_FRAME_BYTES] bytes; none of them were allocated or read.
     *
     * @property size the announced number of bytes.
     * @since 1.0.0
     */
    public class FrameTooLarge internal constructor(public val size: Long) : ProtocolFailure {
        /**
         * Compares the size.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is FrameTooLarge && other.size == size

        /**
         * Hashes the size.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = size.hashCode()

        /**
         * Shows the size.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "FrameTooLarge(size=$size)"
    }

    /**
     * The body of a frame is no message of the protocol.
     *
     * @property reason why.
     * @property at where, as the type of the message and the name of its field, such as `Call.channel`, the type
     *   alone, the type and the number of a key the type does not know, or empty for the whole body.
     * @since 1.0.0
     */
    public class Malformed internal constructor(public val reason: MalformedReason, public val at: String) :
        ProtocolFailure {
        /**
         * Compares the reason and the place.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Malformed && other.reason == reason && other.at == at

        /**
         * Hashes the reason and the place.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(reason, at).hashCode()

        /**
         * Shows the reason and the place.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Malformed(reason=$reason, at=$at)"
    }

    /**
     * The other side speaks another version of the protocol than [Protocol.VERSION].
     *
     * @property protocol the version it named.
     * @since 1.0.0
     */
    public class UnsupportedProtocol internal constructor(public val protocol: Int) : ProtocolFailure {
        /**
         * Compares the version.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is UnsupportedProtocol && other.protocol == protocol

        /**
         * Hashes the version.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = protocol

        /**
         * Shows the version.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "UnsupportedProtocol(protocol=$protocol)"
    }

    /**
     * The addon process presented a token other than the one the server expects.
     *
     * @since 1.0.0
     */
    public object Unauthorized : ProtocolFailure {
        /**
         * Shows the failure.
         *
         * @return `Unauthorized`.
         * @since 1.0.0
         */
        override fun toString(): String = "Unauthorized"
    }

    /**
     * A message came that its receiver never takes, or not at this point of the session, such as a `Load` sent to a
     * server or a `Start` before the settings.
     *
     * @property type the type of the message.
     * @since 1.0.0
     */
    public class Unexpected internal constructor(public val type: MessageType) : ProtocolFailure {
        /**
         * Compares the type.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Unexpected && other.type == type

        /**
         * Hashes the type.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = type.hashCode()

        /**
         * Shows the type.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Unexpected(type=$type)"
    }

    /**
     * A reply answers no call or health check this side waits for.
     *
     * @property problem why.
     * @property id the id the reply names.
     * @since 1.0.0
     */
    public class Correlation internal constructor(public val problem: CorrelationProblem, public val id: Long) :
        ProtocolFailure {
        /**
         * Compares the problem and the id.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Correlation && other.problem == problem && other.id == id

        /**
         * Hashes the problem and the id.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(problem, id).hashCode()

        /**
         * Shows the problem and the id.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Correlation(problem=$problem, id=$id)"
    }

    /**
     * The parts of an archive were refused.
     *
     * @property problem why.
     * @since 1.0.0
     */
    public class Archive internal constructor(public val problem: ArchiveProblem) : ProtocolFailure {
        /**
         * Compares the problem.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Archive && other.problem == problem

        /**
         * Hashes the problem.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = problem.hashCode()

        /**
         * Shows the problem.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Archive(problem=$problem)"
    }

    /**
     * The buffer of a collector of the notifications of a channel was full while the session closes on an overflow.
     *
     * @property channel the channel.
     * @since 1.0.0
     */
    public class Overflow internal constructor(public val channel: ChannelName) : ProtocolFailure {
        /**
         * Compares the channel.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Overflow && other.channel == channel

        /**
         * Hashes the channel.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = channel.hashCode()

        /**
         * Shows the channel.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Overflow(channel=$channel)"
    }

    /**
     * The other side did not send what the session waited for within its timeout.
     *
     * @since 1.0.0
     */
    public object TimedOut : ProtocolFailure {
        /**
         * Shows the failure.
         *
         * @return `TimedOut`.
         * @since 1.0.0
         */
        override fun toString(): String = "TimedOut"
    }

    /**
     * The session closed before or while it waited.
     *
     * @property reason why it closed.
     * @since 1.0.0
     */
    public class Closed internal constructor(public val reason: ByeReason) : ProtocolFailure {
        /**
         * Compares the reason.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Closed && other.reason == reason

        /**
         * Hashes the reason.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = reason.hashCode()

        /**
         * Shows the reason.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Closed(reason=$reason)"
    }
}
