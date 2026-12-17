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

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * The limits of process isolation.
 *
 * @since 1.0.0
 */
public object Limits {
    /**
     * The longest timeout and the longest interval between two heartbeats, the longest timeout of a session of
     * `kaddon-remote`.
     *
     * @since 1.0.0
     */
    public val MAX_TIMEOUT: Duration = 10.minutes

    /**
     * The most restarts a [RestartPolicy.backoff] allows.
     *
     * @since 1.0.0
     */
    public const val MAX_RESTARTS: Int = 100

    /**
     * The shortest stable period of a [RestartPolicy.backoff], one minute, so that a client that keeps failing soon
     * after its start is never restarted at once again and again.
     *
     * @since 1.0.0
     */
    public val MIN_STABLE_AFTER: Duration = 1.minutes

    /**
     * The longest stable period of a [RestartPolicy.backoff], twelve hours, half the longest timeout of a command of
     * Knot, so that a client that runs until the timeout of its command ends counts as stable.
     *
     * @since 1.0.0
     */
    public val MAX_STABLE_AFTER: Duration = 12.hours
}
