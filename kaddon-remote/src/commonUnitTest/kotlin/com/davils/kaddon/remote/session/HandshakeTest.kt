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

import com.davils.kaddon.remote.Protocol
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.RemoteEvent
import com.davils.kaddon.remote.Role
import com.davils.kaddon.remote.fixture.SERVER_VERSION
import com.davils.kaddon.remote.fixture.TOKEN
import com.davils.kaddon.remote.fixture.bench
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.fixture.open
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.Hello
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.remote.message.MessageType
import com.davils.kaddon.remote.message.Ready
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlin.time.Duration.Companion.seconds

class HandshakeTest : FunSpec({
    coroutineTestScope = true

    context("a handshake with the right token and protocol") {
        test("opens both sides, the server answering with its version") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                val ready = sessions.open()
                ready shouldBe Ready(protocol = Protocol.VERSION, version = SERVER_VERSION)
                sessions.server.state.value shouldBe SessionState.Open
                sessions.client.state.value shouldBe SessionState.Open
                settle()
                events.payloads shouldContain RemoteEvent.Opened(Role.Server)
                events.payloads shouldContain RemoteEvent.Opened(Role.Client)
                sessions.server.toString() shouldBe "ServerSession(state=Open)"
                sessions.client.toString() shouldBe "ClientSession(state=Open)"
            }
        }
    }

    context("a handshake with the wrong token") {
        test("refuses the client with Unauthorized") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                val accepted = async { sessions.server.accept(filled(size = 32, value = 8), SERVER_VERSION) }
                val ready = sessions.client.hello(TOKEN)
                accepted.await() shouldBe Outcome.Failure(ProtocolFailure.Unauthorized)
                ready shouldBe Outcome.Failure(ProtocolFailure.Closed(ByeReason.Unauthorized))
                sessions.server.state.value shouldBe SessionState.Closed(ByeReason.Unauthorized, isRemote = false)
                settle()
                events.payloads shouldContain RemoteEvent.Refused(Role.Server, ProtocolFailure.Unauthorized)
            }
        }

        test("refuses a token of another length") {
            bench(testCoroutineScheduler) {
                val (server, peer) = serverWithPeer()
                val accepted = async { server.accept(TOKEN, SERVER_VERSION) }
                peer.send(Hello(protocol = Protocol.VERSION, token = filled(size = 31, value = 7)))
                accepted.await() shouldBe Outcome.Failure(ProtocolFailure.Unauthorized)
                peer.receive() shouldBe Bye(ByeReason.Unauthorized)
                peer.receive() shouldBe null
            }
        }
    }

    context("a handshake with another protocol") {
        test("is refused by the server with Unsupported") {
            bench(testCoroutineScheduler) {
                val (server, peer) = serverWithPeer()
                val accepted = async { server.accept(TOKEN, SERVER_VERSION) }
                peer.send(Hello(protocol = Protocol.VERSION + 1, token = TOKEN))
                accepted.await() shouldBe Outcome.Failure(ProtocolFailure.UnsupportedProtocol(Protocol.VERSION + 1))
                peer.receive() shouldBe Bye(ByeReason.Unsupported)
            }
        }

        test("is refused by the client with Unsupported") {
            bench(testCoroutineScheduler) {
                val (client, peer) = clientWithPeer()
                val ready = async { client.hello(TOKEN) }
                peer.receive() shouldBe Hello(protocol = Protocol.VERSION, token = TOKEN)
                peer.send(Ready(protocol = 0, version = SERVER_VERSION))
                ready.await() shouldBe Outcome.Failure(ProtocolFailure.UnsupportedProtocol(protocol = 0))
                peer.receive() shouldBe Bye(ByeReason.Unsupported)
                client.state.value shouldBe SessionState.Closed(ByeReason.Unsupported, isRemote = false)
            }
        }
    }

    context("a handshake that does not finish in time") {
        test("times out on the server after the timeout of the handshake") {
            bench(testCoroutineScheduler) {
                val (server, peer) = serverWithPeer { timeouts { handshake = 3.seconds } }
                val mark = scheduler.timeSource.markNow()
                server.accept(TOKEN, SERVER_VERSION) shouldBe Outcome.Failure(ProtocolFailure.TimedOut)
                mark.elapsedNow() shouldBe 3.seconds
                peer.receive() shouldBe Bye(ByeReason.TimedOut)
            }
        }

        test("times out on the client after the timeout of the handshake") {
            bench(testCoroutineScheduler) {
                val (client, peer) = clientWithPeer()
                client.hello(TOKEN) shouldBe Outcome.Failure(ProtocolFailure.TimedOut)
                peer.receive() shouldBe Hello(protocol = Protocol.VERSION, token = TOKEN)
                peer.receive() shouldBe Bye(ByeReason.TimedOut)
            }
        }
    }

    context("messages around the handshake") {
        test("close the server when anything but Hello comes first") {
            bench(testCoroutineScheduler) {
                val (server, peer) = serverWithPeer()
                peer.send(Health(id = 1))
                server.accept(TOKEN, SERVER_VERSION) shouldBe
                    Outcome.Failure(ProtocolFailure.Closed(ByeReason.Violation))
                peer.receive() shouldBe Bye(ByeReason.Violation)
                settle()
                events.payloads shouldContain
                    RemoteEvent.Violated(Role.Server, ProtocolFailure.Unexpected(MessageType.Health), isClosing = true)
            }
        }

        test("close the server when a second Hello comes before it accepts") {
            bench(testCoroutineScheduler) {
                val (server, peer) = serverWithPeer()
                peer.send(Hello(protocol = Protocol.VERSION, token = TOKEN))
                peer.send(Hello(protocol = Protocol.VERSION, token = TOKEN))
                settle()
                server.state.value shouldBe SessionState.Closed(ByeReason.Violation, isRemote = false)
            }
        }

        test("close the server when Hello comes after it opened") {
            bench(testCoroutineScheduler) {
                val (server, peer) = serverWithPeer()
                val accepted = async { server.accept(TOKEN, SERVER_VERSION) }
                peer.send(Hello(protocol = Protocol.VERSION, token = TOKEN))
                accepted.await() shouldBe Outcome.Success(Unit)
                peer.receive() shouldBe Ready(protocol = Protocol.VERSION, version = SERVER_VERSION)
                peer.send(Hello(protocol = Protocol.VERSION, token = TOKEN))
                peer.receive() shouldBe Bye(ByeReason.Violation)
            }
        }

        test("end the handshake when the other side says Bye") {
            bench(testCoroutineScheduler) {
                val (server, peer) = serverWithPeer()
                peer.send(Bye(ByeReason.Failed))
                server.accept(TOKEN, SERVER_VERSION) shouldBe Outcome.Failure(ProtocolFailure.Closed(ByeReason.Failed))
                server.state.value shouldBe SessionState.Closed(ByeReason.Failed, isRemote = true)
            }
        }

        test("refuse a second hello of the client and a Ready nobody asked for") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.open()
                sessions.client.hello(TOKEN) shouldBe Outcome.Failure(ProtocolFailure.Unexpected(MessageType.Hello))
                shouldThrow<IllegalArgumentException> { sessions.client.hello(filled(size = 0)) }
            }
            bench(testCoroutineScheduler) {
                val (client, peer) = clientWithPeer()
                peer.send(Ready(protocol = Protocol.VERSION, version = SERVER_VERSION))
                peer.receive() shouldBe Bye(ByeReason.Violation)
                client.state.value shouldBe SessionState.Closed(ByeReason.Violation, isRemote = false)
            }
        }

        test("refuse to send anything but the handshake before the session opened") {
            bench(testCoroutineScheduler) {
                val sessions = pair()
                sessions.server.load(filled(size = 1)) shouldBe Outcome.Failure(CallFailure.NotOpen)
                sessions.server.start() shouldBe Outcome.Failure(CallFailure.NotOpen)
                sessions.server.health() shouldBe Outcome.Failure(CallFailure.NotOpen)
                val record = Log(level = LogLevel.Info, logger = "a", message = "", fields = emptyMap())
                sessions.client.log(record) shouldBe Outcome.Failure(CallFailure.NotOpen)
            }
        }
    }
})
