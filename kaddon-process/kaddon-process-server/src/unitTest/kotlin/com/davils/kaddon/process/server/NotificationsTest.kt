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

import com.davils.kaddon.process.server.fixture.TICKS
import com.davils.kaddon.process.server.fixture.processBench
import com.davils.kaddon.process.server.fixture.threadedBench
import com.davils.kaddon.remote.session.SessionOptionsBuilder
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.toList
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val ROUNDS: Int = 200

private val WORDS: List<String> = List(SessionOptionsBuilder.DEFAULT_NOTIFICATION_BUFFER) { index -> "tick $index" }

class NotificationsTest : FunSpec({
    coroutineTestScope = true

    context("the notifications of a remote addon") {
        test("deliver a notification sent right before Bye and then end") {
            processBench(testCoroutineScheduler) {
                val gate = CompletableDeferred<Unit>()
                val launcher = launcherOf(clients.announcing(gate, listOf("last")))
                val remote = loaded(isolationOf(launcher) { restart = RestartPolicy.NEVER })
                val ticks = async(start = CoroutineStart.UNDISPATCHED) { remote.notifications(TICKS).toList() }
                gate.complete(Unit) shouldBe true
                testCoroutineScheduler.advanceTimeBy(1.seconds)
                remote.state.value shouldBe RemoteState.Failed
                ticks.isCompleted shouldBe true
                ticks.await() shouldBe listOf("last")
            }
        }

        test("deliver a notification sent while the addon stops and then end") {
            processBench(testCoroutineScheduler) {
                val launcher = launcherOf(clients.parting("last"))
                val remote = loaded(isolationOf(launcher))
                val ticks = async(start = CoroutineStart.UNDISPATCHED) { remote.notifications(TICKS).toList() }
                val _ = host.unload(remote.id)
                remote.state.value shouldBe RemoteState.Stopped
                ticks.await() shouldBe listOf("last")
            }
        }

        test("continue in the same collection with the first notifications of the process after a restart") {
            processBench(testCoroutineScheduler) {
                val gate = CompletableDeferred<Unit>()
                val launcher = launcherOf(clients.announcing(gate, listOf("one")), clients.prompt("two"))
                val remote = loaded(isolationOf(launcher))
                val ticks = async(start = CoroutineStart.UNDISPATCHED) { remote.notifications(TICKS).toList() }
                gate.complete(Unit) shouldBe true
                testCoroutineScheduler.advanceTimeBy(1.minutes)
                remote.state.value shouldBe RemoteState.Running
                launcher.processes.size shouldBe 2
                ticks.isActive shouldBe true
                val _ = host.unload(remote.id)
                ticks.await() shouldBe listOf("one", "two")
            }
        }

        test("end at once for a collection that starts after the addon stopped") {
            processBench(testCoroutineScheduler) {
                val launcher = launcherOf(clients.parting("last"))
                val remote = loaded(isolationOf(launcher))
                val _ = host.unload(remote.id)
                val late = async(start = CoroutineStart.UNDISPATCHED) { remote.notifications(TICKS).toList() }
                late.isCompleted shouldBe true
                late.await() shouldBe emptyList()
            }
        }

        test("end once the scope of the host ends") {
            processBench(testCoroutineScheduler) {
                val launcher = launcherOf(clients.serving)
                val remote = loaded(isolationOf(launcher))
                val ticks = async(start = CoroutineStart.UNDISPATCHED) { remote.notifications(TICKS).toList() }
                testCoroutineScheduler.advanceTimeBy(1.seconds)
                host.scope.cancel()
                settle()
                ticks.isCompleted shouldBe true
                ticks.await().isNotEmpty() shouldBe true
            }
        }

        test("end after every notification sent before Bye, on threads, every time") {
            repeat(ROUNDS) { _ ->
                threadedBench(testCoroutineScheduler) {
                    val gate = CompletableDeferred<Unit>()
                    val launcher = launcherOf(clients.announcing(gate, WORDS))
                    val remote = loaded(isolationOf(launcher) { restart = RestartPolicy.NEVER })
                    val ticks = async(start = CoroutineStart.UNDISPATCHED) { remote.notifications(TICKS).toList() }
                    gate.complete(Unit) shouldBe true
                    ticks.await() shouldBe WORDS
                    remote.state.value shouldBe RemoteState.Failed
                }
            }
        }
    }
})
