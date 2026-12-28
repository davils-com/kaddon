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

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Describes how long the addons of a host may take for each step of their lives. Each timeout must be positive and
 * at most [Limits.MAX_TIMEOUT].
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class TimeoutsBuilder internal constructor() : ValidatingBuilder<Timeouts>() {
    override val subject: String get() = "timeouts"

    /**
     * How long the start of one addon may take; [DEFAULT_START] by default.
     *
     * @since 1.0.0
     */
    public var start: Duration = DEFAULT_START
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long the work one addon declared for after the start may take; [DEFAULT_STARTED] by default.
     *
     * @since 1.0.0
     */
    public var started: Duration = DEFAULT_STARTED
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long the stop of one addon, and the release of its origin, may take; [DEFAULT_STOP] by default.
     *
     * @since 1.0.0
     */
    public var stop: Duration = DEFAULT_STOP
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long the unload of an addon waits for the executions of pipelines that run its interceptors, and how long
     * each drain and each resume of an extension point may take; [DEFAULT_DRAIN] by default. An addon that bounds its
     * drain itself, such as a server that finishes its running calls, needs a longer timeout here than its own.
     *
     * @since 1.0.0
     */
    public var drain: Duration = DEFAULT_DRAIN
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long the health check of one addon may take; [DEFAULT_HEALTH] by default.
     *
     * @since 1.0.0
     */
    public var health: Duration = DEFAULT_HEALTH
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): Timeouts =
        Timeouts(start = start, started = started, stop = stop, drain = drain, health = health)

    /**
     * The defaults of the timeouts.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default timeout of the start, 30 seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_START: Duration = 30.seconds

        /**
         * The default timeout of the started, 30 seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_STARTED: Duration = 30.seconds

        /**
         * The default timeout of the stop, 30 seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_STOP: Duration = 30.seconds

        /**
         * The default timeout of the drain, 10 seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_DRAIN: Duration = 10.seconds

        /**
         * The default timeout of the health, 5 seconds.
         *
         * @since 1.0.0
         */
        public val DEFAULT_HEALTH: Duration = 5.seconds
    }
}
