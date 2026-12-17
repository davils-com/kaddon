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

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Duration

/**
 * The timeouts of process isolation, as [TimeoutsBuilder] describes them. Every timeout is positive and at most
 * [Limits.MAX_TIMEOUT]; a value outside is reported with [ViolationCodes.INVALID_TIMEOUT].
 *
 * Immutable and thread-safe.
 *
 * @property handshake how long the server waits for the client to start, connect and prove its token.
 * @property start how long the server waits for the addon to start in the client.
 * @property call how long a call of a channel may take.
 * @property stop how long the server waits for the addon to stop and then for the process to end, before it ends the
 *   process tree.
 * @property heartbeat the time between two heartbeats of a running addon.
 * @property health how long the server waits for the answer to a heartbeat before the addon counts as unresponsive.
 * @since 1.0.0
 */
public class Timeouts internal constructor(
    public val handshake: Duration,
    public val start: Duration,
    public val call: Duration,
    public val stop: Duration,
    public val heartbeat: Duration,
    public val health: Duration,
) : Validatable {
    private val all: List<Duration> get() = listOf(handshake, start, call, stop, heartbeat, health)

    override fun ValidationScope.validate() {
        if (!isAllowed(handshake)) fail(::handshake, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        if (!isAllowed(start)) fail(::start, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        if (!isAllowed(call)) fail(::call, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        if (!isAllowed(stop)) fail(::stop, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        if (!isAllowed(heartbeat)) fail(::heartbeat, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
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
    override fun toString(): String = "Timeouts(handshake=$handshake, start=$start, call=$call, stop=$stop, " +
        "heartbeat=$heartbeat, health=$health)"

    /**
     * The default timeouts.
     *
     * @since 1.0.0
     */
    public companion object {
        private val MESSAGE: String = "must be positive and at most ${Limits.MAX_TIMEOUT}"

        /**
         * The timeouts of a [TimeoutsBuilder] that changes nothing.
         *
         * @since 1.0.0
         */
        public val DEFAULT: Timeouts = Timeouts(
            handshake = TimeoutsBuilder.DEFAULT_HANDSHAKE,
            start = TimeoutsBuilder.DEFAULT_START,
            call = TimeoutsBuilder.DEFAULT_CALL,
            stop = TimeoutsBuilder.DEFAULT_STOP,
            heartbeat = TimeoutsBuilder.DEFAULT_HEARTBEAT,
            health = TimeoutsBuilder.DEFAULT_HEALTH,
        )

        private fun isAllowed(timeout: Duration): Boolean = timeout.isPositive() && timeout <= Limits.MAX_TIMEOUT
    }
}
