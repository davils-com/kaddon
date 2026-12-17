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

import com.davils.kaddon.core.addon.AddonEvent
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.process.client.ClientEnvironment
import com.davils.kaddon.process.server.fixture.ECHO
import com.davils.kaddon.process.server.fixture.ECHO_ID
import com.davils.kaddon.process.server.fixture.EXIT_CODE
import com.davils.kaddon.process.server.fixture.TERMINATED
import com.davils.kaddon.process.server.fixture.TICKS
import com.davils.kaddon.process.server.fixture.processBench
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.session.CallFailure
import com.davils.knot.process.ProcessResult
import com.davils.kore.core.outcome.Outcome
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val ECHO_ADDON: AddonId = AddonId(ECHO_ID)

private const val PROCESSES_OF_TWO_RESTARTS: Int = 3

private const val STABLE_LOSSES: Int = 6

class RestartTest : FunSpec({
    coroutineTestScope = true

    test("restarts a process that ended with a fresh token and keeps the proxy addon") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving)
            val remote = loaded(isolationOf(launcher))
            val ticks = async {
                val notifications = remote.notifications(TICKS)
                notifications.take(2).toList()
            }
            testCoroutineScheduler.advanceTimeBy(1.seconds)
            val first = launcher.processes.single()
            first.exit(1)
            testCoroutineScheduler.advanceTimeBy(1.minutes)
            remote.state.value shouldBe RemoteState.Running
            remote.call(ECHO, "again") shouldBe Outcome.Success("echo again")
            ticks.await() shouldBe listOf("tick", "tick")
            val second = launcher.processes.last()
            second shouldNotBe first
            second.variable(ClientEnvironment.TOKEN) shouldNotBe first.variable(ClientEnvironment.TOKEN)
            events.payloads shouldBe listOf(
                ProcessEvent.Started(addon = ECHO_ADDON, restarts = 0),
                ProcessEvent.Lost(addon = ECHO_ADDON, failure = ProcessFailure.Exited(1)),
                ProcessEvent.Started(addon = ECHO_ADDON, restarts = 1),
            )
            failedAddons() shouldBe listOf(ECHO_ADDON)
            addonEvents.payloads.last() shouldBe AddonEvent.Recovered(host.identity, ECHO_ADDON)
            val health = host.health()
            health.status shouldBe HealthStatus.Up
            health.addons.single().state shouldBe AddonState.Running
            host.addons.running shouldBe listOf(ECHO_ADDON)
        }
    }

    test("recovers the proxy addon after every restart that succeeds") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving)
            val remote = loaded(isolationOf(launcher))
            testCoroutineScheduler.advanceTimeBy(1.seconds)
            launcher.processes.single().exit(1)
            testCoroutineScheduler.advanceTimeBy(1.minutes)
            launcher.processes.last().exit(1)
            testCoroutineScheduler.advanceTimeBy(1.minutes)
            remote.state.value shouldBe RemoteState.Running
            val recoveries = addonEvents.payloads.filterIsInstance<AddonEvent.Recovered>()
            recoveries.size shouldBe 2
            failedAddons() shouldBe listOf(ECHO_ADDON, ECHO_ADDON)
            host.health().status shouldBe HealthStatus.Up
        }
    }

    test("gives the addon up once its restarts are spent and refuses calls from then on") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving, clients.exiting)
            val isolation = isolationOf(launcher) {
                restart = RestartPolicy.backoff(host = host, maxRestarts = 2, initial = 1.seconds)
            }
            val remote = loaded(isolation)
            launcher.processes.single().exit(1)
            testCoroutineScheduler.advanceTimeBy(10.minutes)
            remote.state.value shouldBe RemoteState.Failed
            launcher.processes.size shouldBe PROCESSES_OF_TWO_RESTARTS
            remote.call(ECHO, "hello") shouldBe Outcome.Failure(CallFailure.NotOpen)
            val health = host.health()
            health.status shouldBe HealthStatus.Degraded
            health.addons.single().state shouldBe AddonState.Failed
            events.payloads.last() shouldBe ProcessEvent.GaveUp(ECHO_ADDON, ProcessFailure.Exited(EXIT_CODE))
            remote.notifications(TICKS).toList() shouldBe emptyList()
            logger.records.map { record -> record.message } shouldContain "The process of an addon was given up"
        }
    }

    test("never gives up a client that runs longer than the stable period between its losses") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving)
            val isolation = isolationOf(launcher) {
                restart = RestartPolicy.backoff(host = host, maxRestarts = 2, initial = 1.seconds)
            }
            val remote = loaded(isolation)
            repeat(STABLE_LOSSES) { _ ->
                testCoroutineScheduler.advanceTimeBy(RestartPolicy.DEFAULT_STABLE_AFTER + 1.minutes)
                launcher.processes.last().exit(1)
            }
            testCoroutineScheduler.advanceTimeBy(1.minutes)
            remote.state.value shouldBe RemoteState.Running
            launcher.processes.size shouldBe STABLE_LOSSES + 1
            remote.call(ECHO, "still") shouldBe Outcome.Success("echo still")
            events.payloads.filterIsInstance<ProcessEvent.GaveUp>() shouldBe emptyList()
        }
    }

    test("ends a client that misses its heartbeat") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.unresponsive)
            val isolation = isolationOf(launcher) {
                restart = RestartPolicy.NEVER
                timeouts {
                    heartbeat = 1.seconds
                    health = 1.seconds
                }
            }
            val remote = loaded(isolation)
            testCoroutineScheduler.advanceTimeBy(5.seconds)
            remote.state.value shouldBe RemoteState.Failed
            val process = launcher.processes.single()
            process.isAlive shouldBe false
            process.terminations.get() shouldNotBe 0
            events.payloads.last() shouldBe ProcessEvent.GaveUp(ECHO_ADDON, ProcessFailure.Unresponsive)
        }
    }

    test("reports a client whose health check fails as down and loses a process that timed out") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.faulty)
            val isolation = isolationOf(launcher) {
                restart = RestartPolicy.NEVER
                timeouts { heartbeat = 1.seconds }
            }
            val remote = loaded(isolation)
            testCoroutineScheduler.advanceTimeBy(2.seconds)
            host.health().status shouldBe HealthStatus.Down
            launcher.processes.single().timeOut()
            settle()
            remote.state.value shouldBe RemoteState.Failed
            events.payloads.last() shouldBe ProcessEvent.GaveUp(ECHO_ADDON, ProcessFailure.Exited(null))
        }
    }

    test("ends the process of a client that closed its session") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.leaving)
            val isolation = isolationOf(launcher) { restart = RestartPolicy.NEVER }
            val remote = loaded(isolation)
            testCoroutineScheduler.advanceTimeBy(5.seconds)
            remote.state.value shouldBe RemoteState.Failed
            val process = launcher.processes.single()
            process.terminations.get() shouldNotBe 0
            events.payloads.last() shouldBe
                ProcessEvent.GaveUp(ECHO_ADDON, ProcessFailure.Disconnected(ByeReason.Requested))
        }
    }

    test("ends every process at once when the host is cancelled") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving)
            val _ = loaded(isolationOf(launcher))
            testCoroutineScheduler.advanceTimeBy(1.seconds)
            host.scope.cancel()
            settle()
            val process = launcher.processes.single()
            process.isAlive shouldBe false
            process.await().shouldBeInstanceOf<ProcessResult.Exited>().exitCode shouldBe TERMINATED
        }
    }
})
