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

package com.davils.kaddon.remote.session

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.RemoteEvent
import com.davils.kaddon.remote.Role
import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.channel.NotificationChannel
import com.davils.kaddon.remote.channel.RemoteCodecs
import com.davils.kaddon.remote.fixture.TICKS
import com.davils.kaddon.remote.fixture.bench
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.fixture.hex
import com.davils.kaddon.remote.fixture.onThreads
import com.davils.kaddon.remote.fixture.open
import com.davils.kaddon.remote.fixture.openServer
import com.davils.kaddon.remote.fixture.valuesOf
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.remote.message.Notify
import com.davils.kaddon.testing.TestHosts
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

private const val LETTERS: Int = 4
private const val OVERFLOWING: Int = 3
private const val ROUNDS: Int = 200
private const val RECORDS: Int = 6
private const val DROPPED: String = "kaddon.remote.dropped"
private const val SERVER: String = "server"

private fun record(index: Int): Log =
    Log(level = LogLevel.Info, logger = "addon", message = "line $index", fields = emptyMap())

class NotificationsTest : FunSpec({
    coroutineTestScope = true

    context("notifications") {
        test("reach every collector of their channel in order") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.open()
                val ticks = sessions.server.notifications(TICKS)
                val first = async(start = CoroutineStart.UNDISPATCHED) { ticks.take(2).toList() }
                val second = async(start = CoroutineStart.UNDISPATCHED) { ticks.take(2).toList() }
                settle()
                sessions.client.notify(TICKS, "one") shouldBe Outcome.Success(Unit)
                sessions.client.notify(TICKS, "two") shouldBe Outcome.Success(Unit)
                first.await() shouldBe listOf("one", "two")
                second.await() shouldBe listOf("one", "two")
            }
        }

        test("are dropped and counted when nobody collects them or their codec refuses them") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer()
                peer.send(Notify(channel = TICKS.name, payload = filled(size = 1, value = 0x61)))
                settle()
                val ticks = server.notifications(TICKS)
                val received = async(start = CoroutineStart.UNDISPATCHED) { ticks.take(1).toList() }
                settle()
                peer.send(Notify(channel = TICKS.name, payload = hex("FF")))
                peer.send(Notify(channel = TICKS.name, payload = filled(size = 1, value = 0x62)))
                received.await() shouldBe listOf("b")
                registry.valuesOf(DROPPED) shouldBe mapOf(
                    listOf(TestHosts.NAME, SERVER, "unrouted") to 1.0,
                    listOf(TestHosts.NAME, SERVER, "malformed") to 1.0,
                )
            }
        }

        test("end when the session closes") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.open()
                val received = async(start = CoroutineStart.UNDISPATCHED) {
                    sessions.server.notifications(TICKS).toList()
                }
                val logs = async(start = CoroutineStart.UNDISPATCHED) { sessions.server.logs.toList() }
                settle()
                sessions.client.close()
                received.await() shouldBe emptyList()
                logs.await() shouldBe emptyList()
                sessions.client.notify(TICKS, "late") shouldBe Outcome.Failure(CallFailure.Closed(ByeReason.Requested))
            }
        }

        test("refuse a notification beyond the limit before they send it") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.open()
                val blobs = NotificationChannel(ChannelName("test.blobs"), RemoteCodecs.bytes)
                sessions.client.notify(blobs, filled(Limits.MAX_PAYLOAD_BYTES + 1)) shouldBe
                    Outcome.Failure(CallFailure.TooLarge)
            }
        }
    }

    context("a collector that falls behind") {
        test("loses the newest notifications, keeps the session open by default and still ends") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer { notificationBuffer = 1 }
                val gate = CompletableDeferred<Unit>()
                val slow = async(start = CoroutineStart.UNDISPATCHED) {
                    val ticks = server.notifications(TICKS)
                    val gated = ticks.map { tick ->
                        gate.await()
                        tick
                    }
                    gated.toList()
                }
                settle()
                repeat(LETTERS) { index ->
                    peer.send(Notify(channel = TICKS.name, payload = filled(size = 1, value = 0x61 + index)))
                    settle()
                }
                server.state.value shouldBe SessionState.Open
                registry.valuesOf(DROPPED) shouldBe mapOf(listOf(TestHosts.NAME, SERVER, "overflow") to 2.0)
                peer.send(Bye(ByeReason.Requested))
                settle()
                gate.complete(Unit) shouldBe true
                slow.await() shouldBe listOf("a", "b")
            }
        }

        test("closes the session when the policy of overflow closes") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer {
                    notificationBuffer = 1
                    overflow = ViolationPolicy.Close
                }
                val stuck = async(start = CoroutineStart.UNDISPATCHED) {
                    server.notifications(TICKS).collect { _ -> awaitCancellation() }
                }
                settle()
                repeat(OVERFLOWING) { index ->
                    peer.send(Notify(channel = TICKS.name, payload = filled(size = 1, value = 0x61 + index)))
                    settle()
                }
                peer.receive() shouldBe Bye(ByeReason.Violation)
                server.state.value shouldBe SessionState.Closed(ByeReason.Violation, isRemote = false)
                events.payloads shouldContain
                    RemoteEvent.Violated(Role.Server, ProtocolFailure.Overflow(TICKS.name), isClosing = true)
                stuck.cancel()
            }
        }
    }

    context("log records") {
        test("reach the server up to the rate per second and are dropped and counted beyond it") {
            bench(testCoroutineScheduler) {
                val sessions = pair(serverOptions = { logRate = 2 })
                sessions.open()
                val logs = async(start = CoroutineStart.UNDISPATCHED) {
                    sessions.server.logs
                        .take(3)
                        .toList()
                }
                settle()
                repeat(times = 3) { index -> sessions.client.log(record(index)) shouldBe Outcome.Success(Unit) }
                delay(1.seconds)
                sessions.client.log(record(index = 3))
                logs.await() shouldBe listOf(record(index = 0), record(index = 1), record(index = 3))
                registry.valuesOf(DROPPED) shouldBe mapOf(listOf(TestHosts.NAME, SERVER, "log") to 1.0)
            }
        }

        test("lose the oldest records of a collector that falls behind but never the end") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer { notificationBuffer = 2 }
                val gate = CompletableDeferred<Unit>()
                val slow = async(start = CoroutineStart.UNDISPATCHED) {
                    val gated = server.logs.map { log ->
                        gate.await()
                        log
                    }
                    gated.toList()
                }
                repeat(RECORDS) { index -> peer.send(record(index)) }
                peer.send(Bye(ByeReason.Requested))
                settle()
                gate.complete(Unit) shouldBe true
                slow.await() shouldBe listOf(record(index = 0), record(index = 4), record(index = 5))
            }
        }
    }

    context("the close of a session") {
        test("comes after every record and notification the session took before, every time") {
            onThreads {
                repeat(ROUNDS) { round ->
                    bench(testCoroutineScheduler) {
                        val (server, peer) = openServer()
                        val logs = async(start = CoroutineStart.UNDISPATCHED) { server.logs.toList() }
                        val ticks = async(start = CoroutineStart.UNDISPATCHED) {
                            server.notifications(TICKS).toList()
                        }
                        peer.send(record(round))
                        peer.send(Notify(channel = TICKS.name, payload = filled(size = 1, value = 0x61)))
                        peer.send(Bye(ByeReason.Failed))
                        logs.await() shouldBe listOf(record(round))
                        ticks.await() shouldBe listOf("a")
                    }
                }
            }
        }

        test("ends a collection that starts after it at once") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer()
                peer.send(Bye(ByeReason.Requested))
                settle()
                server.state.value shouldBe SessionState.Closed(ByeReason.Requested, isRemote = true)
                withTimeout(1.seconds) { server.logs.toList() } shouldBe emptyList()
                withTimeout(1.seconds) { server.notifications(TICKS).toList() } shouldBe emptyList()
            }
        }
    }
})
