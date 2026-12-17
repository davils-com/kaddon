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

import com.davils.kaddon.remote.message.ByeReason

/**
 * The state of a session.
 *
 * @since 1.0.0
 */
public sealed interface SessionState {
    /**
     * The handshake has not completed yet; only `Hello`, `Ready` and `Bye` are sent.
     *
     * @since 1.0.0
     */
    public object Opening : SessionState {
        /**
         * Shows the state.
         *
         * @return `Opening`.
         * @since 1.0.0
         */
        override fun toString(): String = "Opening"
    }

    /**
     * The handshake succeeded.
     *
     * @since 1.0.0
     */
    public object Open : SessionState {
        /**
         * Shows the state.
         *
         * @return `Open`.
         * @since 1.0.0
         */
        override fun toString(): String = "Open"
    }

    /**
     * The session ended and its connection is closed; it never opens again.
     *
     * @property reason why.
     * @property isRemote whether the other side ended it.
     * @since 1.0.0
     */
    public class Closed internal constructor(public val reason: ByeReason, public val isRemote: Boolean) :
        SessionState {
        /**
         * Compares the reason and the side that ended it.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same state.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Closed && other.reason == reason && other.isRemote == isRemote

        /**
         * Hashes the reason and the side that ended it.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(reason, isRemote).hashCode()

        /**
         * Shows the reason and the side that ended it.
         *
         * @return the state as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Closed(reason=$reason, isRemote=$isRemote)"
    }
}
