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

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.kheck.Logger
import com.davils.krypt.primitive.Crypto

/**
 * Describes the options of a session for [serverSession] and [clientSession]. Every option has a default; each limit
 * lies between 1 and its hard maximum in [com.davils.kaddon.remote.Limits], and a value outside is reported with
 * [com.davils.kaddon.remote.ViolationCodes.INVALID_LIMIT].
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class SessionOptionsBuilder internal constructor() : ValidatingBuilder<SessionOptions>() {
    private var timeouts: Timeouts? = null

    override val subject: String get() = "session"

    /**
     * The most calls and health checks a server waits for at once, and an addon process serves at once;
     * [DEFAULT_IN_FLIGHT] by default.
     *
     * @since 1.0.0
     */
    public var maxInFlight: Int = DEFAULT_IN_FLIGHT
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most notifications each collector of a channel buffers, and the most log records each collector of the logs
     * of a server buffers; [DEFAULT_NOTIFICATION_BUFFER] by default.
     *
     * @since 1.0.0
     */
    public var notificationBuffer: Int = DEFAULT_NOTIFICATION_BUFFER
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most log records a server takes from its addon process per second; [DEFAULT_LOG_RATE] by default.
     *
     * @since 1.0.0
     */
    public var logRate: Int = DEFAULT_LOG_RATE
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most bytes of an archive; [DEFAULT_ARCHIVE_BYTES] by default.
     *
     * @since 1.0.0
     */
    public var archiveBytes: Int = DEFAULT_ARCHIVE_BYTES
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * What happens to a reply that answers no call or health check that waits; [ViolationPolicy.Close] by default.
     *
     * @since 1.0.0
     */
    public var replies: ViolationPolicy = ViolationPolicy.Close
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * What happens to a notification that arrives for a collector whose buffer holds as many as it may;
     * [ViolationPolicy.Drop] by default, which drops the newest notification for that collector.
     *
     * @since 1.0.0
     */
    public var overflow: ViolationPolicy = ViolationPolicy.Drop
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The logger of the session; [Logger.None] by default.
     *
     * @since 1.0.0
     */
    public var logger: Logger = Logger.None
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The cryptography that computes the SHA-256 digest of an archive; a [Crypto] with the default environment by
     * default.
     *
     * @since 1.0.0
     */
    public var crypto: Crypto = Crypto()
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Declares how long the session waits; [Timeouts.DEFAULT] applies without this block.
     *
     * @param block the timeouts.
     * @since 1.0.0
     */
    public fun timeouts(block: TimeoutsBuilder.() -> Unit) {
        timeouts = nested(TimeoutsBuilder(), ::timeouts, block)
    }

    override fun assemble(): SessionOptions = SessionOptions(
        timeouts = timeouts ?: Timeouts.DEFAULT,
        maxInFlight = maxInFlight,
        notificationBuffer = notificationBuffer,
        logRate = logRate,
        archiveBytes = archiveBytes,
        replies = replies,
        overflow = overflow,
        logger = logger,
        crypto = crypto,
    )

    /**
     * The defaults of the options.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default number of calls in flight, 64.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_IN_FLIGHT: Int = 64

        /**
         * The default buffer of a channel, 64 notifications.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_NOTIFICATION_BUFFER: Int = 64

        /**
         * The default rate of log records, 100 per second.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_LOG_RATE: Int = 100

        /**
         * The default limit of the bytes of an archive, 64 MiB.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_ARCHIVE_BYTES: Int = 67_108_864
    }
}
