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

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Duration

/**
 * How long an [ArchiveLoader] watches a released class space, as [TimeoutsBuilder] describes it.
 *
 * Immutable and thread-safe.
 *
 * @property release how long a released class space may stay reachable before it is reported as retained.
 * @property poll how often a released class space is checked.
 * @since 1.0.0
 */
public class Timeouts internal constructor(public val release: Duration, public val poll: Duration) : Validatable {
    override fun ValidationScope.validate() {
        if (!isAllowed(release)) fail(::release, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        val isPollAllowed = isAllowed(poll) && poll <= release
        if (!isPollAllowed) fail(::poll, POLL_MESSAGE, ViolationCodes.INVALID_TIMEOUT)
    }

    /**
     * Compares both timeouts.
     *
     * @param other the object to compare with.
     * @return whether [other] has the same timeouts.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Timeouts && other.release == release && other.poll == poll

    /**
     * Hashes both timeouts.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(release, poll).hashCode()

    /**
     * Shows both timeouts.
     *
     * @return the timeouts as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Timeouts(release=$release, poll=$poll)"

    /**
     * The default timeouts.
     *
     * @since 1.0.0
     */
    public companion object {
        private val MESSAGE: String = "must be positive and at most ${Limits.MAX_RELEASE_TIMEOUT}"
        private const val POLL_MESSAGE: String = "must be positive and at most the release timeout"

        /**
         * The timeouts of a [TimeoutsBuilder] that changes nothing.
         *
         * @since 1.0.0
         */
        public val DEFAULT: Timeouts =
            Timeouts(release = TimeoutsBuilder.DEFAULT_RELEASE, poll = TimeoutsBuilder.DEFAULT_POLL)

        private fun isAllowed(timeout: Duration): Boolean =
            timeout.isPositive() && timeout <= Limits.MAX_RELEASE_TIMEOUT
    }
}
