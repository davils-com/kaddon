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

import com.davils.kaddon.process.server.Limits
import com.davils.kaddon.process.server.ProcessFailure
import com.davils.kaddon.process.server.RestartPolicy
import com.davils.kaddon.process.server.ViolationCodes
import com.davils.kaddon.process.server.fixture.processBench
import com.davils.kore.core.validation.report.ValidationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.comparables.shouldBeBetween
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val RESTARTS: Int = 3
private const val STABLE_RUNS: Int = 25
private val STABLE: Duration = 10.minutes

class BackoffRestartsTest : FunSpec({
    coroutineTestScope = true

    test("restarts at most as often as allowed, each after a jittered doubling delay, and returns the last failure") {
        processBench(testCoroutineScheduler) {
            val policy = RestartPolicy.backoff(
                host = host,
                maxRestarts = RESTARTS,
                initial = 1.seconds,
                maximum = 4.seconds,
            )
            val times = CopyOnWriteArrayList<Duration>()
            val start = testCoroutineScheduler.timeSource.markNow()
            val last = policy.restarting(ProcessFailure.Unresponsive) {
                times += start.elapsedNow()
                ProcessFailure.Exited(times.size)
            }
            last shouldBe ProcessFailure.Exited(RESTARTS)
            times.size shouldBe RESTARTS
            (times[1] - times[0]).shouldBeBetween(lower = 500.milliseconds, upper = 1500.milliseconds)
            (times[2] - times[1]).shouldBeBetween(lower = 1.seconds, upper = 3.seconds)
            policy.toString() shouldBe "BackoffRestarts(3)"
        }
    }

    test("never gives up a process whose losses are spaced beyond the stable period and restarts it at once") {
        processBench(testCoroutineScheduler) {
            val policy = RestartPolicy.backoff(host = host, maxRestarts = RESTARTS, stableAfter = STABLE)
            val times = CopyOnWriteArrayList<Duration>()
            val start = testCoroutineScheduler.timeSource.markNow()
            val last = policy.restarting(ProcessFailure.Unresponsive) {
                times += start.elapsedNow()
                if (times.size <= STABLE_RUNS) delay(STABLE + 1.seconds)
                ProcessFailure.Exited(times.size)
            }
            last shouldBe ProcessFailure.Exited(STABLE_RUNS + RESTARTS)
            times.size shouldBe STABLE_RUNS + RESTARTS
            val gaps = times.zipWithNext { earlier, later -> later - earlier }
            gaps.take(STABLE_RUNS).toSet() shouldBe setOf(STABLE + 1.seconds)
        }
    }

    test("gives up a process that fails just before the stable period after its restarts") {
        processBench(testCoroutineScheduler) {
            val policy = RestartPolicy.backoff(host = host, maxRestarts = RESTARTS, stableAfter = STABLE)
            val runs = CopyOnWriteArrayList<Int>()
            val last = policy.restarting(ProcessFailure.Unresponsive) {
                runs += runs.size
                delay(STABLE - 1.milliseconds)
                ProcessFailure.Exited(runs.size)
            }
            last shouldBe ProcessFailure.Exited(RESTARTS)
        }
    }

    test("counts a process that runs exactly the stable period as stable and counts from zero again after it") {
        processBench(testCoroutineScheduler) {
            val policy = RestartPolicy.backoff(host = host, maxRestarts = RESTARTS, stableAfter = STABLE)
            val runs = CopyOnWriteArrayList<Int>()
            val last = policy.restarting(ProcessFailure.Unresponsive) {
                runs += runs.size
                if (runs.size == RESTARTS) delay(STABLE)
                ProcessFailure.Exited(runs.size)
            }
            last shouldBe ProcessFailure.Exited(RESTARTS + RESTARTS)
        }
    }

    test("accepts a stable period within its limits and refuses one outside, also without restarts") {
        processBench(testCoroutineScheduler) {
            val accepted = listOf(Limits.MIN_STABLE_AFTER, RestartPolicy.DEFAULT_STABLE_AFTER, Limits.MAX_STABLE_AFTER)
            accepted.forEach { period ->
                RestartPolicy.backoff(host = host, stableAfter = period).toString() shouldBe "BackoffRestarts(5)"
            }
            val refused = listOf(
                Limits.MIN_STABLE_AFTER - 1.milliseconds,
                Limits.MAX_STABLE_AFTER + 1.milliseconds,
                Duration.ZERO,
                -STABLE,
                Duration.INFINITE,
            )
            refused.forEach { period ->
                listOf(0, RESTARTS).forEach { restarts ->
                    val refusal = shouldThrow<ValidationException> {
                        RestartPolicy.backoff(host = host, maxRestarts = restarts, stableAfter = period)
                    }
                    refusal.report.errors.map { violation -> violation.code } shouldBe
                        listOf(ViolationCodes.INVALID_STABLE_PERIOD)
                }
            }
        }
    }

    test("never restarts without restarts and refuses a count beyond its limits") {
        processBench(testCoroutineScheduler) {
            RestartPolicy.backoff(host = host, maxRestarts = 0) shouldBe RestartPolicy.NEVER
            shouldThrow<IllegalArgumentException> { RestartPolicy.backoff(host = host, maxRestarts = -1) }
            shouldThrow<IllegalArgumentException> { RestartPolicy.backoff(host = host, maxRestarts = 101) }
        }
    }
})
