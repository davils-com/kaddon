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
import com.davils.kaddon.remote.ArchiveProblem
import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.Protocol
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.RemoteEvent
import com.davils.kaddon.remote.Role
import com.davils.kaddon.remote.fixture.BrokenConnection
import com.davils.kaddon.remote.fixture.HOST_VERSION
import com.davils.kaddon.remote.fixture.SETTINGS
import com.davils.kaddon.remote.fixture.TOKEN
import com.davils.kaddon.remote.fixture.bench
import com.davils.kaddon.remote.fixture.connectionPair
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.fixture.open
import com.davils.kaddon.remote.fixture.running
import com.davils.kaddon.remote.fixture.valuesOf
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Hello
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.message.Settings
import com.davils.kaddon.remote.message.Start
import com.davils.kaddon.remote.message.Started
import com.davils.kaddon.remote.message.Stop
import com.davils.kaddon.remote.message.Stopped
import com.davils.kaddon.testing.TestHosts
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import com.davils.krypt.core.algorithm.DigestAlgorithm
import com.davils.krypt.core.encoding.Hex
import com.davils.krypt.primitive.Crypto
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration.Companion.seconds

private const val PARTS: Int = 3

private const val THRICE: Double = 3.0

class LifecycleTest : FunSpec({
    coroutineTestScope = true

    context("loading an archive") {
        test("hands the archive in parts to the agent, which checks its digest") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.open()
                val archive = ByteString(ByteArray(Limits.MAX_PART_BYTES * 2 + 5) { index -> index.toByte() })
                sessions.host.load(archive) shouldBe Outcome.Success(Unit)
                val received = sessions.agent
                    .archive()
                    .shouldBeInstanceOf<Outcome.Success<ReceivedArchive>>()
                    .value
                received.bytes shouldBe archive
                received.digest shouldBe Crypto().digests.digest(data = archive, algorithm = DigestAlgorithm.Sha256)
                received.toString() shouldBe "ReceivedArchive(bytes=${archive.size}, digest=sha256:${Hex.encode(
                    received.digest,
                )})"
                registry.valuesOf("kaddon.remote.frames")[listOf(TestHosts.NAME, "host", "out")] shouldBe
                    (PARTS + 1).toDouble()
            }
        }

        test("refuses an empty archive and one beyond its largest size") {
            bench(testCoroutineScheduler) {
                val sessions = pair(hostOptions = { archiveBytes = 4 })
                sessions.open()
                sessions.host.load(ByteString()) shouldBe Outcome.Failure(CallFailure.TooLarge)
                sessions.host.load(filled(size = 5)) shouldBe Outcome.Failure(CallFailure.TooLarge)
            }
        }

        test("closes the agent when the archive breaks its limit") {
            bench(testCoroutineScheduler) {
                val sessions = pair(agentOptions = { archiveBytes = 4 })
                sessions.open()
                sessions.host.load(filled(size = 5)) shouldBe Outcome.Success(Unit)
                sessions.agent.archive() shouldBe
                    Outcome.Failure(ProtocolFailure.Archive(ArchiveProblem.TooLarge))
                settle()
                sessions.host.state.value shouldBe SessionState.Closed(ByeReason.Violation, isRemote = true)
            }
        }
    }

    context("the life of an addon process") {
        test("configures, starts, checks the health of, stops and closes the addon process") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.running()
                sessions.agent.health { HealthStatus.Degraded }
                sessions.host.health() shouldBe Outcome.Success(HealthStatus.Degraded)
                val stopped = async { sessions.host.stop() }
                sessions.agent.awaitStop() shouldBe Outcome.Success(Unit)
                sessions.agent.stopped() shouldBe Outcome.Success(Unit)
                stopped.await() shouldBe Outcome.Success(Unit)
                sessions.host.close()
                settle()
                sessions.host.state.value shouldBe SessionState.Closed(ByeReason.Requested, isRemote = false)
                sessions.agent.state.value shouldBe SessionState.Closed(ByeReason.Requested, isRemote = true)
                events.payloads shouldContain RemoteEvent.Closed(Role.Host, ByeReason.Requested, isRemote = false)
                events.payloads shouldContain RemoteEvent.Closed(Role.Agent, ByeReason.Requested, isRemote = true)
                registry.valuesOf("kaddon.remote.calls") shouldBe mapOf(
                    listOf(TestHosts.NAME, "host", "Success") to THRICE,
                )
                logger.records.map { record -> record.message } shouldContain "A session was closed"
            }
        }

        test("refuses to answer start and stop the host did not ask for") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.open()
                shouldThrow<IllegalStateException> { sessions.agent.started() }
                shouldThrow<IllegalStateException> { sessions.agent.stopped() }
            }
        }

        test("times out a start and a stop the agent does not answer") {
            bench(testCoroutineScheduler) {
                val sessions = pair(hostOptions = {
                    timeouts {
                        start = 2.seconds
                        stop = 2.seconds
                    }
                })
                sessions.open()
                sessions.host.load(filled(size = 1))
                sessions.host.configure(emptyMap())
                sessions.host.start() shouldBe Outcome.Failure(CallFailure.TimedOut)
                sessions.agent.awaitStart() shouldBe Outcome.Success(Unit)
                sessions.agent.started() shouldBe Outcome.Success(Unit)
                settle()
                sessions.host.state.value shouldBe SessionState.Closed(ByeReason.Violation, isRemote = false)
            }
        }

        test("ends every wait of the agent when the session closes") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.open()
                sessions.host.close(ByeReason.Failed)
                settle()
                val closed = Outcome.Failure(ProtocolFailure.Closed(ByeReason.Failed))
                sessions.agent.archive() shouldBe closed
                sessions.agent.settings() shouldBe closed
                sessions.agent.awaitStart() shouldBe closed
                sessions.agent.awaitStop() shouldBe closed
                sessions.host.start() shouldBe Outcome.Failure(CallFailure.Closed(ByeReason.Failed))
                sessions.host.close()
            }
        }

        test("ends a wait for Started when the session closes") {
            bench(testCoroutineScheduler) {
                val (host, peer) = hostWithPeer()
                val accepted = async { host.accept(TOKEN, HOST_VERSION) }
                peer.send(Hello(protocol = Protocol.VERSION, token = TOKEN))
                accepted.await()
                val started = async { host.start() }
                peer.receive()
                peer.receive() shouldBe Start
                peer.send(Bye(ByeReason.Failed))
                started.await() shouldBe Outcome.Failure(CallFailure.Closed(ByeReason.Failed))
            }
        }
    }

    context("the order of the messages of the agent") {
        test("closes the agent on settings, start or stop out of order") {
            listOf(
                Settings(SETTINGS),
                Start,
                Stop,
                Load(part = 0, total = 1, digest = filled(size = Limits.DIGEST_BYTES), bytes = filled(size = 1)),
            ).forEachIndexed { index, message ->
                bench(testCoroutineScheduler) {
                    val (agent, peer) = agentWithPeer()
                    val ready = async { agent.hello(TOKEN) }
                    peer.receive()
                    peer.send(Ready(protocol = Protocol.VERSION, version = HOST_VERSION))
                    ready.await().getOrNull() shouldBe Ready(protocol = Protocol.VERSION, version = HOST_VERSION)
                    val isLoading = index == PARTS
                    if (isLoading) {
                        peer.send(
                            Load(
                                part = 0,
                                total = 2,
                                digest = filled(size = Limits.DIGEST_BYTES),
                                bytes = filled(size = 1),
                            ),
                        )
                    }
                    peer.send(message)
                    peer.receive() shouldBe Bye(ByeReason.Violation)
                }
            }
        }

        test("closes the host on Started or Stopped it did not ask for") {
            listOf(Started, Stopped).forEach { message ->
                bench(testCoroutineScheduler) {
                    val (host, peer) = hostWithPeer()
                    val accepted = async { host.accept(TOKEN, HOST_VERSION) }
                    peer.send(Hello(protocol = Protocol.VERSION, token = TOKEN))
                    accepted.await()
                    peer.receive()
                    peer.send(message)
                    peer.receive() shouldBe Bye(ByeReason.Violation)
                }
            }
        }
    }

    context("the connection") {
        test("closes the session when it ends") {
            bench(testCoroutineScheduler) {
                val (host, peer) = hostWithPeer()
                peer.close()
                settle()
                host.state.value shouldBe SessionState.Closed(ByeReason.Disconnected, isRemote = true)
            }
        }

        test("closes the session when a send fails or the host ends") {
            bench(testCoroutineScheduler) {
                val session = hostSession(host = host, connection = BrokenConnection(isReceiving = true))
                session.load(filled(size = 1)) shouldBe Outcome.Failure(CallFailure.NotOpen)
                session.close(ByeReason.Requested)
                session.state.value shouldBe SessionState.Closed(ByeReason.Disconnected, isRemote = true)
            }
            bench(testCoroutineScheduler) {
                val session = hostSession(host = host, connection = BrokenConnection(isReceiving = false))
                settle()
                session.state.value shouldBe SessionState.Closed(ByeReason.Disconnected, isRemote = true)
            }
            bench(testCoroutineScheduler) {
                val (near, _) = connectionPair()
                val session = hostSession(host = host, connection = near)
                host.scope.cancel()
                settle()
                session.state.value shouldBe SessionState.Closed(ByeReason.Disconnected, isRemote = false)
            }
        }
    }
})
