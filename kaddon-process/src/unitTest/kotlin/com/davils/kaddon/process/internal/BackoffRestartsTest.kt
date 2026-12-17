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

package com.davils.kaddon.process.internal

import com.davils.kaddon.process.ProcessFailure
import com.davils.kaddon.process.RestartPolicy
import com.davils.kaddon.process.fixture.processBench
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.shouldBe
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val RESTARTS: Int = 3

class BackoffRestartsTest : FunSpec({
    coroutineTestScope = true

    test("restarts at most as often as allowed, waiting longer each time, and returns the last failure") {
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
            (times[2] - times[1]).shouldBeGreaterThanOrEqualTo(times[1] - times[0])
            policy.toString() shouldBe "BackoffRestarts(3)"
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
