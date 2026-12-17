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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Describes how long a session waits for the other side. Every timeout is positive and at most
 * [com.davils.kaddon.remote.Limits.MAX_TIMEOUT]; a value outside is reported with
 * [com.davils.kaddon.remote.ViolationCodes.INVALID_TIMEOUT]. The timeouts run on the dispatcher of the host, so a test
 * runs them in virtual time.
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class TimeoutsBuilder internal constructor() : ValidatingBuilder<Timeouts>() {
    override val subject: String get() = "timeouts"

    /**
     * How long a server waits for the `Hello` of the addon process, and the addon process for the `Ready` of its
     * server; [DEFAULT_HANDSHAKE] by default.
     *
     * @since 1.0.0
     */
    public var handshake: Duration = DEFAULT_HANDSHAKE
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long a server waits for the answer to a call; [DEFAULT_CALL] by default.
     *
     * @since 1.0.0
     */
    public var call: Duration = DEFAULT_CALL
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long a server waits for `Started`; [DEFAULT_START] by default.
     *
     * @since 1.0.0
     */
    public var start: Duration = DEFAULT_START
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long a server waits for `Stopped`; [DEFAULT_STOP] by default.
     *
     * @since 1.0.0
     */
    public var stop: Duration = DEFAULT_STOP
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long a server waits for the answer to a health check; [DEFAULT_HEALTH] by default.
     *
     * @since 1.0.0
     */
    public var health: Duration = DEFAULT_HEALTH
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): Timeouts =
        Timeouts(handshake = handshake, call = call, start = start, stop = stop, health = health)

    /**
     * The defaults of the timeouts.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default timeout of the handshake, ten seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_HANDSHAKE: Duration = 10.seconds

        /**
         * The default timeout of a call, thirty seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_CALL: Duration = 30.seconds

        /**
         * The default timeout of the start of the addon, one minute.
         *
         * @since 1.0.0
         */
        public val DEFAULT_START: Duration = 1.minutes

        /**
         * The default timeout of the stop of the addon, thirty seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_STOP: Duration = 30.seconds

        /**
         * The default timeout of a health check, ten seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_HEALTH: Duration = 10.seconds
    }
}
