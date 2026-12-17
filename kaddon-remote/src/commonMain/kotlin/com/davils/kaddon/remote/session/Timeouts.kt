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

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.ViolationCodes
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.reflect.KProperty0
import kotlin.time.Duration

/**
 * How long a session waits for the other side, as [TimeoutsBuilder] describes it.
 *
 * Immutable and thread-safe.
 *
 * @property handshake how long the handshake may take.
 * @property call how long a server waits for the answer to a call.
 * @property start how long a server waits for `Started`.
 * @property stop how long a server waits for `Stopped`.
 * @property health how long a server waits for the answer to a health check.
 * @since 1.0.0
 */
public class Timeouts internal constructor(
    public val handshake: Duration,
    public val call: Duration,
    public val start: Duration,
    public val stop: Duration,
    public val health: Duration,
) : Validatable {
    private val values: List<Duration>
        get() = listOf(handshake, call, start, stop, health)

    override fun ValidationScope.validate() {
        listOf(::handshake, ::call, ::start, ::stop, ::health).forEach { property -> checkTimeout(property) }
    }

    /**
     * Compares every timeout.
     *
     * @param other the object to compare with.
     * @return whether [other] has the same timeouts.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Timeouts && other.values == values

    /**
     * Hashes every timeout.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = values.hashCode()

    /**
     * Shows every timeout.
     *
     * @return the timeouts as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "Timeouts(handshake=$handshake, call=$call, start=$start, stop=$stop, health=$health)"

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
            call = TimeoutsBuilder.DEFAULT_CALL,
            start = TimeoutsBuilder.DEFAULT_START,
            stop = TimeoutsBuilder.DEFAULT_STOP,
            health = TimeoutsBuilder.DEFAULT_HEALTH,
        )

        private fun ValidationScope.checkTimeout(property: KProperty0<Duration>) {
            val timeout = property.get()
            if (timeout.isPositive() && timeout <= Limits.MAX_TIMEOUT) return
            fail(property, MESSAGE, ViolationCodes.INVALID_TIMEOUT)
        }
    }
}
