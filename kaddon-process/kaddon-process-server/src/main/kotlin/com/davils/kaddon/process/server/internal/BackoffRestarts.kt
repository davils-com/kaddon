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

package com.davils.kaddon.process.server.internal

import com.davils.kaddon.core.Host
import com.davils.kaddon.process.server.ProcessFailure
import com.davils.kaddon.process.server.RestartPolicy
import com.davils.kontinuity.core.Environment
import com.davils.kontinuity.core.backoff.exponential
import com.davils.kontinuity.core.backoff.jittered
import com.davils.kontinuity.core.backoff.proportional
import com.davils.kontinuity.core.environment
import com.davils.kontinuity.retry.Retry
import com.davils.kontinuity.retry.retry
import kotlin.time.Duration
import kotlin.time.TimeSource

private const val NAME: String = "kaddon.process.server.restarts"

internal class BackoffRestarts(
    host: Host,
    maxRestarts: Int,
    initial: Duration,
    maximum: Duration,
    private val stableAfter: Duration,
) : RestartPolicy {
    private val timeSource: TimeSource.WithComparableMarks = host.timeSource
    private val environment: Environment = environment {
        timeSource = host.timeSource
        events(host.events)
        meters(host.meters)
    }
    private val retry: Retry = retry(name = NAME, environment = environment) {
        maxAttempts = maxRestarts
        backoff = exponential(initial = initial, maximum = maximum).jittered(proportional())
        results { failIf<Run> { run -> !run.isStable } }
    }

    override suspend fun restarting(cause: ProcessFailure, restart: suspend () -> ProcessFailure): ProcessFailure {
        while (true) {
            val run = retry.execute { ran(restart) }
            if (!run.isStable) return run.failure
        }
    }

    override fun toString(): String = "BackoffRestarts(${retry.config.maxAttempts})"

    private suspend fun ran(restart: suspend () -> ProcessFailure): Run {
        val started = timeSource.markNow()
        val failure = restart()
        return Run(failure = failure, isStable = started.elapsedNow() >= stableAfter)
    }

    private data class Run(val failure: ProcessFailure, val isStable: Boolean)
}
