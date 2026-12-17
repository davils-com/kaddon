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

import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.session.CallFailure

/**
 * Why the process of an addon could not be started or was lost. Shows states, codes and reasons, never anything the
 * process sent.
 *
 * @since 1.0.0
 */
public sealed interface ProcessFailure {
    /**
     * The address could not be bound, such as because it is in use or because the operating system refused it.
     *
     * @since 1.0.0
     */
    public object Unreachable : ProcessFailure {
        /**
         * Shows the failure.
         *
         * @return `Unreachable`.
         * @since 1.0.0
         */
        override fun toString(): String = "Unreachable"
    }

    /**
     * No client connected within the handshake timeout.
     *
     * @since 1.0.0
     */
    public object NotConnected : ProcessFailure {
        /**
         * Shows the failure.
         *
         * @return `NotConnected`.
         * @since 1.0.0
         */
        override fun toString(): String = "NotConnected"
    }

    /**
     * The process ended, did not start or ran out of the timeout of its command.
     *
     * @property exitCode the exit code, or `null` if the process did not start or was ended at its timeout.
     * @since 1.0.0
     */
    public class Exited internal constructor(public val exitCode: Int?) : ProcessFailure {
        /**
         * Compares the exit codes.
         *
         * @param other the object to compare with.
         * @return whether [other] is a failure with the same exit code.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Exited && other.exitCode == exitCode

        /**
         * Hashes the exit code.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = exitCode.hashCode()

        /**
         * Shows the exit code.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Exited(exitCode=${exitCode ?: NONE})"

        private companion object {
            private const val NONE: String = "none"
        }
    }

    /**
     * The handshake of the session failed, such as because the token was wrong.
     *
     * @property failure the failure of the protocol.
     * @since 1.0.0
     */
    public class Refused internal constructor(public val failure: ProtocolFailure) : ProcessFailure {
        /**
         * Compares the failures.
         *
         * @param other the object to compare with.
         * @return whether [other] is a refusal with the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Refused && other.failure == failure

        /**
         * Hashes the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = failure.hashCode()

        /**
         * Shows the failure.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Refused(failure=$failure)"
    }

    /**
     * Sending the archive or the settings or starting the addon failed, such as because the client refused the
     * archive and closed the session.
     *
     * @property failure the failure of the call.
     * @since 1.0.0
     */
    public class Rejected internal constructor(public val failure: CallFailure) : ProcessFailure {
        /**
         * Compares the failures.
         *
         * @param other the object to compare with.
         * @return whether [other] is a rejection with the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Rejected && other.failure == failure

        /**
         * Hashes the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = failure.hashCode()

        /**
         * Shows the failure.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Rejected(failure=$failure)"
    }

    /**
     * The session of a running addon closed, such as because the connection was lost or the client broke the protocol.
     *
     * @property reason why the session closed.
     * @since 1.0.0
     */
    public class Disconnected internal constructor(public val reason: ByeReason) : ProcessFailure {
        /**
         * Compares the reasons.
         *
         * @param other the object to compare with.
         * @return whether [other] is a disconnection for the same reason.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Disconnected && other.reason == reason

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
        override fun toString(): String = "Disconnected(reason=$reason)"
    }

    /**
     * A running addon did not answer a heartbeat within the health timeout.
     *
     * @since 1.0.0
     */
    public object Unresponsive : ProcessFailure {
        /**
         * Shows the failure.
         *
         * @return `Unresponsive`.
         * @since 1.0.0
         */
        override fun toString(): String = "Unresponsive"
    }
}
