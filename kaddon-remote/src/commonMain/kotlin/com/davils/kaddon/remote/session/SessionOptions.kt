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
import com.davils.kore.kheck.Logger
import com.davils.krypt.primitive.Crypto
import kotlin.reflect.KProperty0

/**
 * The options of a session, as [SessionOptionsBuilder] describes them.
 *
 * Immutable and thread-safe.
 *
 * @property timeouts how long the session waits for the other side.
 * @property maxInFlight the most calls and health checks a server waits for at once, and the most calls and health
 *   checks an addon process serves at once.
 * @property notificationBuffer the most notifications each collector of a channel buffers, and the most log records
 *   each collector of the logs of a server buffers.
 * @property logRate the most log records a server takes from its addon process per second.
 * @property archiveBytes the most bytes of an archive.
 * @property replies what happens to a reply that answers no call or health check that waits.
 * @property overflow what happens to a notification that arrives for a collector whose buffer holds as many as it may.
 * @property logger the logger of the session.
 * @property crypto the cryptography that computes the digest of an archive.
 * @since 1.0.0
 */
public class SessionOptions internal constructor(
    public val timeouts: Timeouts,
    public val maxInFlight: Int,
    public val notificationBuffer: Int,
    public val logRate: Int,
    public val archiveBytes: Int,
    public val replies: ViolationPolicy,
    public val overflow: ViolationPolicy,
    public val logger: Logger,
    public val crypto: Crypto,
) : Validatable {
    override fun ValidationScope.validate() {
        checkLimit(::maxInFlight, Limits.MAX_IN_FLIGHT)
        checkLimit(::notificationBuffer, Limits.MAX_NOTIFICATION_BUFFER)
        checkLimit(::logRate, Limits.MAX_LOG_RATE)
        checkLimit(::archiveBytes, Limits.MAX_ARCHIVE_BYTES)
    }

    /**
     * Shows the limits and the policies.
     *
     * @return the options as text.
     * @since 1.0.0
     */
    override fun toString(): String = "SessionOptions(timeouts=$timeouts, maxInFlight=$maxInFlight, " +
        "notificationBuffer=$notificationBuffer, logRate=$logRate, archiveBytes=$archiveBytes, replies=$replies, " +
        "overflow=$overflow)"

    private companion object {
        private fun ValidationScope.checkLimit(property: KProperty0<Int>, maximum: Int) {
            if (property.get() in 1..maximum) return
            fail(property, "must lie between 1 and $maximum", ViolationCodes.INVALID_LIMIT)
        }
    }
}
