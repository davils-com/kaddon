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

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Describes how long an [ArchiveLoader] watches a released class space. Both timeouts are positive and at most
 * [Limits.MAX_RELEASE_TIMEOUT], and the poll is at most the release; a value outside is reported with
 * [ViolationCodes.INVALID_TIMEOUT].
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class TimeoutsBuilder internal constructor() : ValidatingBuilder<Timeouts>() {
    override val subject: String get() = "timeouts"

    /**
     * How long a released class space may stay reachable before it is reported as retained; [DEFAULT_RELEASE] by
     * default.
     *
     * @since 1.0.0
     */
    public var release: Duration = DEFAULT_RELEASE
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How often a released class space is checked; [DEFAULT_POLL] by default.
     *
     * @since 1.0.0
     */
    public var poll: Duration = DEFAULT_POLL
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): Timeouts = Timeouts(release = release, poll = poll)

    /**
     * The defaults of the timeouts.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default release timeout, one minute.
         *
         * @since 1.0.0
         */
        public val DEFAULT_RELEASE: Duration = 1.minutes

        /**
         * The default poll interval, one second.
         *
         * @since 1.0.0
         */
        public val DEFAULT_POLL: Duration = 1.seconds
    }
}
