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

package com.davils.kaddon.remote.session

import com.davils.kaddon.remote.channel.CodecFailure
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.FaultCode

/**
 * Why a call, a health check, a lifecycle request or a message a session sends did not succeed.
 *
 * @since 1.0.0
 */
public sealed interface CallFailure {
    /**
     * The handshake has not completed yet.
     *
     * @since 1.0.0
     */
    public object NotOpen : CallFailure {
        /**
         * Shows the failure.
         *
         * @return `NotOpen`.
         * @since 1.0.0
         */
        override fun toString(): String = "NotOpen"
    }

    /**
     * As many calls and health checks wait for their answer as the session allows.
     *
     * @since 1.0.0
     */
    public object Busy : CallFailure {
        /**
         * Shows the failure.
         *
         * @return `Busy`.
         * @since 1.0.0
         */
        override fun toString(): String = "Busy"
    }

    /**
     * No answer came within the timeout; a reply that comes later is a stray reply.
     *
     * @since 1.0.0
     */
    public object TimedOut : CallFailure {
        /**
         * Shows the failure.
         *
         * @return `TimedOut`.
         * @since 1.0.0
         */
        override fun toString(): String = "TimedOut"
    }

    /**
     * The payload is larger than [com.davils.kaddon.remote.Limits.MAX_PAYLOAD_BYTES], or an archive larger than the
     * session takes.
     *
     * @since 1.0.0
     */
    public object TooLarge : CallFailure {
        /**
         * Shows the failure.
         *
         * @return `TooLarge`.
         * @since 1.0.0
         */
        override fun toString(): String = "TooLarge"
    }

    /**
     * The other side answered with a `Fault`.
     *
     * @property code why, from the closed set of the protocol.
     * @since 1.0.0
     */
    public class Faulted internal constructor(public val code: FaultCode) : CallFailure {
        /**
         * Compares the code.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Faulted && other.code == code

        /**
         * Hashes the code.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = code.hashCode()

        /**
         * Shows the code.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Faulted(code=$code)"
    }

    /**
     * The codec of the channel refused the response.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class Malformed internal constructor(public val failure: CodecFailure) : CallFailure {
        /**
         * Compares the failure of the codec.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Malformed && other.failure == failure

        /**
         * Hashes the failure of the codec.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = failure.hashCode()

        /**
         * Shows the failure of the codec.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Malformed(failure=$failure)"
    }

    /**
     * The session is closed, or closed while it waited.
     *
     * @property reason why it closed.
     * @since 1.0.0
     */
    public class Closed internal constructor(public val reason: ByeReason) : CallFailure {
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
