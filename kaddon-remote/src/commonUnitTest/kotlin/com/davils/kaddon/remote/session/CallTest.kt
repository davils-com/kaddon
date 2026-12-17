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

import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.remote.CorrelationProblem
import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.RemoteEvent
import com.davils.kaddon.remote.Role
import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.channel.CodecFailure
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.channel.RemoteCodecs
import com.davils.kaddon.remote.fixture.BLOBS
import com.davils.kaddon.remote.fixture.ECHO
import com.davils.kaddon.remote.fixture.bench
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.fixture.hex
import com.davils.kaddon.remote.fixture.open
import com.davils.kaddon.remote.fixture.openServer
import com.davils.kaddon.remote.fixture.running
import com.davils.kaddon.remote.fixture.runningClient
import com.davils.kaddon.remote.fixture.valuesOf
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Call
import com.davils.kaddon.remote.message.Fault
import com.davils.kaddon.remote.message.FaultCode
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.HealthReply
import com.davils.kaddon.remote.message.Reply
import com.davils.kaddon.testing.TestHosts
import com.davils.kore.core.outcome.Outcome
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlin.time.Duration.Companion.seconds

private const val SERVER: String = "server"

private const val THRICE: Double = 3.0

class CallTest : FunSpec({
    coroutineTestScope = true

    context("a call to a channel the client serves") {
        test("answers with the response of the handler") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.client.serve(ECHO) { request -> request.uppercase() }
                sessions.running()
                sessions.server.call(ECHO, "hello") shouldBe Outcome.Success("HELLO")
                sessions.server.call(ECHO, "") shouldBe Outcome.Success("")
            }
        }

        test("fails with the code of the fault the client answers with") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.client.serve(ECHO) { _ -> error("broken handler") }
                sessions.server.call(ECHO, "early") shouldBe Outcome.Failure(CallFailure.NotOpen)
                sessions.open()
                sessions.server.call(ECHO, "early") shouldBe Outcome.Failure(CallFailure.Faulted(FaultCode.Unavailable))
                sessions.server.load(filled(size = 1))
                sessions.client.archive().shouldBeInstanceOf<Outcome.Success<*>>()
                sessions.server.configure(emptyMap())
                sessions.client.settings() shouldBe Outcome.Success(emptyMap())
                val started = async { sessions.server.start() }
                sessions.client.awaitStart()
                sessions.client.started()
                started.await()
                sessions.server.call(ECHO, "x") shouldBe Outcome.Failure(CallFailure.Faulted(FaultCode.Failed))
                val other = RemoteChannel(ChannelName("test.other"), RemoteCodecs.text(), RemoteCodecs.text())
                sessions.server.call(other, "x") shouldBe Outcome.Failure(CallFailure.Faulted(FaultCode.UnknownChannel))
                registry.valuesOf("kaddon.remote.faults")[listOf(TestHosts.NAME, "client", "Failed")] shouldBe 1.0
                registry.valuesOf("kaddon.remote.calls")[listOf(TestHosts.NAME, SERVER, "Faulted")] shouldBe THRICE
            }
        }

        test("refuses a request the client cannot decode and a response it cannot send") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.client.serve(ECHO) { request -> request }
                sessions.running()
                sessions.server.call(BLOBS, hex("FF")) shouldBe
                    Outcome.Failure(CallFailure.Faulted(FaultCode.Malformed))
            }
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.client.serve(BLOBS) { _ -> filled(Limits.MAX_PAYLOAD_BYTES + 1) }
                sessions.running()
                sessions.server.call(BLOBS, filled(size = 1)) shouldBe Outcome.Failure(
                    CallFailure.Faulted(FaultCode.TooLarge),
                )
            }
        }

        test("refuses a response its own codec cannot decode") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.client.serve(BLOBS) { _ -> hex("FF") }
                sessions.running()
                sessions.server.call(ECHO, "a") shouldBe Outcome.Failure(CallFailure.Malformed(CodecFailure.Malformed))
            }
        }

        test("refuses a request beyond the limit before it sends it") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.running()
                sessions.server.call(BLOBS, filled(Limits.MAX_PAYLOAD_BYTES + 1)) shouldBe
                    Outcome.Failure(CallFailure.TooLarge)
            }
        }
    }

    context("a health check") {
        test("fails without a probe and with a probe that throws") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.running()
                sessions.server.health() shouldBe Outcome.Failure(CallFailure.Faulted(FaultCode.Unavailable))
                sessions.client.health { error("broken probe") }
                sessions.server.health() shouldBe Outcome.Failure(CallFailure.Faulted(FaultCode.Failed))
            }
        }
    }

    context("the timeout of a call") {
        test("ends the call after the timeout in the time of the host") {
            bench(testCoroutineScheduler) {
                val sessions = pair(serverOptions = { timeouts { call = 5.seconds } })
                sessions.client.serve(ECHO) { _ -> awaitCancellation() }
                sessions.running()
                val mark = scheduler.timeSource.markNow()
                sessions.server.call(ECHO, "slow") shouldBe Outcome.Failure(CallFailure.TimedOut)
                mark.elapsedNow() shouldBe 5.seconds
                sessions.server.state.value shouldBe SessionState.Open
            }
        }
    }

    context("the correlation of replies") {
        test("closes the session on a reply to an id never given out") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer()
                peer.send(Reply(id = 9L, payload = filled(size = 0)))
                peer.receive() shouldBe Bye(ByeReason.Violation)
                settle()
                events.payloads shouldContain RemoteEvent.Violated(
                    role = Role.Server,
                    failure = ProtocolFailure.Correlation(CorrelationProblem.Unknown, id = 9),
                    isClosing = true,
                )
                server.state.value shouldBe SessionState.Closed(ByeReason.Violation, isRemote = false)
            }
        }

        test("closes the session on a duplicate reply") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer()
                val answer = async { server.call(BLOBS, filled(size = 1)) }
                val call = peer.receive().shouldBeInstanceOf<Call>()
                peer.send(Reply(id = call.id, payload = filled(size = 2)))
                answer.await() shouldBe Outcome.Success(filled(size = 2))
                peer.send(Reply(id = call.id, payload = filled(size = 2)))
                peer.receive() shouldBe Bye(ByeReason.Violation)
            }
        }

        test("drops and counts a late reply when replies are dropped") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer {
                    replies = ViolationPolicy.Drop
                    timeouts { call = 1.seconds }
                }
                server.call(BLOBS, filled(size = 1)) shouldBe Outcome.Failure(CallFailure.TimedOut)
                val call = peer.receive().shouldBeInstanceOf<Call>()
                peer.send(Fault(id = call.id, code = FaultCode.Busy))
                settle()
                server.state.value shouldBe SessionState.Open
                registry.valuesOf("kaddon.remote.violations")[listOf(TestHosts.NAME, SERVER, "Correlation")] shouldBe
                    1.0
                events.payloads shouldContain RemoteEvent.Violated(
                    role = Role.Server,
                    failure = ProtocolFailure.Correlation(CorrelationProblem.Late, call.id),
                    isClosing = false,
                )
            }
        }

        test("closes the session on an answer of the wrong type") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer()
                val answer = async { server.call(BLOBS, filled(size = 1)) }
                val call = peer.receive().shouldBeInstanceOf<Call>()
                peer.send(HealthReply(id = call.id, status = HealthStatus.Up))
                answer.await() shouldBe Outcome.Failure(CallFailure.Closed(ByeReason.Violation))
            }
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer()
                val answer = async { server.health() }
                val health = peer.receive().shouldBeInstanceOf<Health>()
                peer.send(Reply(id = health.id, payload = filled(size = 0)))
                answer.await() shouldBe Outcome.Failure(CallFailure.Closed(ByeReason.Violation))
            }
        }

        test("closes the client on a call whose id does not increase") {
            bench(testCoroutineScheduler) {
                val (_, peer) = runningClient()
                peer.send(Call(id = 2, channel = ECHO.name, payload = filled(size = 0)))
                peer.receive() shouldBe Fault(id = 2, code = FaultCode.UnknownChannel)
                peer.send(Call(id = 2, channel = ECHO.name, payload = filled(size = 0)))
                peer.receive() shouldBe Bye(ByeReason.Violation)
            }
        }
    }

    context("the limit of calls in flight") {
        test("fails a call beyond the limit of the server at once") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer { maxInFlight = 1 }
                val first = async { server.call(BLOBS, filled(size = 1)) }
                val call = peer.receive().shouldBeInstanceOf<Call>()
                server.call(BLOBS, filled(size = 1)) shouldBe Outcome.Failure(CallFailure.Busy)
                server.health() shouldBe Outcome.Failure(CallFailure.Busy)
                peer.send(Reply(id = call.id, payload = filled(size = 3)))
                first.await() shouldBe Outcome.Success(filled(size = 3))
            }
        }

        test("answers a call beyond the limit of the client with Busy") {
            bench(testCoroutineScheduler) {
                val gate = CompletableDeferred<Unit>()
                val (client, peer) = runningClient { maxInFlight = 1 }
                client.serve(BLOBS) { request ->
                    gate.await()
                    request
                }
                peer.send(Call(id = 1, channel = BLOBS.name, payload = filled(size = 1)))
                peer.send(Call(id = 2, channel = BLOBS.name, payload = filled(size = 2)))
                peer.receive() shouldBe Fault(id = 2, code = FaultCode.Busy)
                gate.complete(Unit)
                peer.receive() shouldBe Reply(id = 1, payload = filled(size = 1))
            }
        }
    }
})
