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

import com.davils.kaddon.core.Host
import com.davils.kaddon.process.server.internal.BackoffRestarts
import com.davils.kaddon.process.server.internal.StablePeriod
import com.davils.kore.core.validation.validateOrThrow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val SUBJECT: String = "restart policy"

/**
 * Decides whether and when the process of an addon is started again after it was lost.
 *
 * The supervisor of an addon calls [restarting] once, after the first process it started for the addon was lost.
 * Every call of `restart` starts a new process with a fresh token and runs it until it is lost too, and returns why.
 * The policy calls `restart` as often as it allows, waiting between the calls as it likes, and returns the failure it
 * gives the addon up with, so the [RemoteAddon.state] of the addon becomes [RemoteState.Failed]. Unloading the addon or
 * stopping its host cancels the policy, wherever it is. A policy may measure how long each call of `restart` ran, on
 * the time source of the host, to tell a process that ran stable from one that keeps failing, as [backoff] does.
 *
 * @since 1.0.0
 */
public fun interface RestartPolicy {
    /**
     * Restarts the process of an addon after it was lost, until the policy gives the addon up.
     *
     * @param cause why the first process was lost.
     * @param restart starts a new process and runs it until it is lost.
     * @return the failure the addon is given up with.
     * @since 1.0.0
     */
    public suspend fun restarting(cause: ProcessFailure, restart: suspend () -> ProcessFailure): ProcessFailure

    /**
     * The policies of Kaddon.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default most restarts of [backoff], 5.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_MAX_RESTARTS: Int = 5

        /**
         * The default first wait of [backoff], one second.
         *
         * @since 1.0.0
         */
        public val DEFAULT_INITIAL: Duration = 1.seconds

        /**
         * The default longest wait of [backoff], one minute.
         *
         * @since 1.0.0
         */
        public val DEFAULT_MAXIMUM: Duration = 1.minutes

        /**
         * The default stable period of [backoff], ten minutes.
         *
         * @since 1.0.0
         */
        public val DEFAULT_STABLE_AFTER: Duration = 10.minutes

        /**
         * A policy that never restarts: the addon is given up with the failure that lost its first process.
         *
         * @since 1.0.0
         */
        public val NEVER: RestartPolicy = RestartPolicy { cause, _ -> cause }

        /**
         * Returns the default policy: at most [maxRestarts] restarts in a row, the first at once and every further one
         * after an exponential backoff of kontinuity from [initial] up to [maximum], with proportional jitter.
         *
         * A restart whose process runs for at least [stableAfter] ends the row: once that process is lost, the policy
         * restarts it at once and counts from zero again, with the backoff from its start. A client that keeps running
         * longer than [stableAfter] between its losses, such as one that runs until the timeout of its command ends it,
         * is therefore never given up, while a client that keeps failing sooner is given up after [maxRestarts]
         * restarts. The period is measured on the time source of [host] from the start of the restart, so it includes
         * the handshake and the start of the addon; it should be well above the timeouts of the isolation that bound
         * them and below the timeout of the command of the client. The first process of an addon always begins a row.
         *
         * The waits run on the dispatcher of the caller and on the time source of [host]; the retries are published and
         * measured on the event bus and the meter registry of [host].
         *
         * @param host the host whose time source, events and meters the policy uses.
         * @param maxRestarts the most restarts in a row, from 0 to [Limits.MAX_RESTARTS]; 0 never restarts.
         * @param initial the first wait, positive.
         * @param maximum the longest wait, at least [initial].
         * @param stableAfter how long a restarted process runs before it ends the row, from [Limits.MIN_STABLE_AFTER]
         *   to [Limits.MAX_STABLE_AFTER].
         * @return the policy.
         * @throws IllegalArgumentException if [maxRestarts] is out of its range.
         * @throws com.davils.kore.core.validation.report.ValidationException if [stableAfter] is out of its range,
         *   reported with [ViolationCodes.INVALID_STABLE_PERIOD], or if a wait is out of the bounds of kontinuity.
         * @since 1.0.0
         */
        public fun backoff(
            host: Host,
            maxRestarts: Int = DEFAULT_MAX_RESTARTS,
            initial: Duration = DEFAULT_INITIAL,
            maximum: Duration = DEFAULT_MAXIMUM,
            stableAfter: Duration = DEFAULT_STABLE_AFTER,
        ): RestartPolicy {
            require(maxRestarts in 0..Limits.MAX_RESTARTS) { "The most restarts are from 0 to ${Limits.MAX_RESTARTS}" }
            val period = StablePeriod(stableAfter).validateOrThrow(SUBJECT)
            if (maxRestarts == 0) return NEVER
            return BackoffRestarts(
                host = host,
                maxRestarts = maxRestarts,
                initial = initial,
                maximum = maximum,
                stableAfter = period.stableAfter,
            )
        }
    }
}
