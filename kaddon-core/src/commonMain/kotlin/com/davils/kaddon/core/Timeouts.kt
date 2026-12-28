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

package com.davils.kaddon.core

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Duration

/**
 * How long the addons of a host may take for each step of their lives, as [TimeoutsBuilder] describes it.
 *
 * Immutable and thread-safe.
 *
 * @property start how long the start of one addon may take.
 * @property started how long the work one addon declared for after the start may take.
 * @property stop how long the stop of one addon, and the release of its origin, may take.
 * @property drain how long the unload of an addon waits for the executions of pipelines that run its interceptors, and
 *   how long each drain and each resume of an extension point may take.
 * @property health how long the health check of one addon may take.
 * @since 1.0.0
 */
public class Timeouts internal constructor(
    public val start: Duration,
    public val started: Duration,
    public val stop: Duration,
    public val drain: Duration,
    public val health: Duration,
) : Validatable {
    private val all: List<Duration> get() = listOf(start, started, stop, drain, health)

    override fun ValidationScope.validate() {
        if (!isAllowed(start)) fail(::start, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        if (!isAllowed(started)) fail(::started, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        if (!isAllowed(stop)) fail(::stop, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        if (!isAllowed(drain)) fail(::drain, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        if (!isAllowed(health)) fail(::health, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
    }

    /**
     * Compares every timeout.
     *
     * @param other the object to compare with.
     * @return whether [other] has the same timeouts.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Timeouts && other.all == all

    /**
     * Hashes every timeout.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = all.hashCode()

    /**
     * Shows every timeout.
     *
     * @return the timeouts as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "Timeouts(start=$start, started=$started, stop=$stop, drain=$drain, health=$health)"

    private companion object {
        private val MESSAGE: String = "must be positive and at most ${Limits.MAX_TIMEOUT}"

        private fun isAllowed(timeout: Duration): Boolean = timeout.isPositive() && timeout <= Limits.MAX_TIMEOUT
    }
}
