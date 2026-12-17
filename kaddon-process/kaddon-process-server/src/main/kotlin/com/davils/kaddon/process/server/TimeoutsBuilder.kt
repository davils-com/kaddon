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

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Describes the timeouts of process isolation; see [Timeouts]. Every timeout is positive and at most
 * [Limits.MAX_TIMEOUT].
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class TimeoutsBuilder internal constructor() : ValidatingBuilder<Timeouts>() {
    override val subject: String get() = "timeouts"

    /**
     * See [Timeouts.handshake]; [DEFAULT_HANDSHAKE] by default.
     *
     * @since 1.0.0
     */
    public var handshake: Duration = DEFAULT_HANDSHAKE
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * See [Timeouts.start]; [DEFAULT_START] by default.
     *
     * @since 1.0.0
     */
    public var start: Duration = DEFAULT_START
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * See [Timeouts.call]; [DEFAULT_CALL] by default.
     *
     * @since 1.0.0
     */
    public var call: Duration = DEFAULT_CALL
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * See [Timeouts.stop]; [DEFAULT_STOP] by default.
     *
     * @since 1.0.0
     */
    public var stop: Duration = DEFAULT_STOP
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * See [Timeouts.heartbeat]; [DEFAULT_HEARTBEAT] by default.
     *
     * @since 1.0.0
     */
    public var heartbeat: Duration = DEFAULT_HEARTBEAT
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * See [Timeouts.health]; [DEFAULT_HEALTH] by default.
     *
     * @since 1.0.0
     */
    public var health: Duration = DEFAULT_HEALTH
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): Timeouts = Timeouts(
        handshake = handshake,
        start = start,
        call = call,
        stop = stop,
        heartbeat = heartbeat,
        health = health,
    )

    /**
     * The defaults of the timeouts.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default handshake timeout, 30 seconds, which leaves a JVM time to start.
         *
         * @since 1.0.0
         */
        public val DEFAULT_HANDSHAKE: Duration = 30.seconds

        /**
         * The default start timeout, one minute.
         *
         * @since 1.0.0
         */
        public val DEFAULT_START: Duration = 1.minutes

        /**
         * The default call timeout, 30 seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_CALL: Duration = 30.seconds

        /**
         * The default stop timeout, 10 seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_STOP: Duration = 10.seconds

        /**
         * The default time between two heartbeats, 5 seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_HEARTBEAT: Duration = 5.seconds

        /**
         * The default health timeout, 5 seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_HEALTH: Duration = 5.seconds
    }
}
