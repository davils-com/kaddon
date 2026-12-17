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
import com.davils.kaddon.remote.MalformedReason
import com.davils.kaddon.remote.Protocol
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.RemoteEvent
import com.davils.kaddon.remote.Role
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.channel.RemoteCodecs
import com.davils.kaddon.remote.fixture.BLOBS
import com.davils.kaddon.remote.fixture.SERVER_VERSION
import com.davils.kaddon.remote.fixture.TICKS
import com.davils.kaddon.remote.fixture.TOKEN
import com.davils.kaddon.remote.fixture.ThrowingCodec
import com.davils.kaddon.remote.fixture.ThrowingLogger
import com.davils.kaddon.remote.fixture.bench
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.fixture.hex
import com.davils.kaddon.remote.fixture.openServer
import com.davils.kaddon.remote.fixture.running
import com.davils.kaddon.remote.fixture.valuesOf
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Call
import com.davils.kaddon.remote.message.FaultCode
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.Hello
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.Notify
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.message.Settings
import com.davils.kaddon.remote.message.Start
import com.davils.kaddon.remote.message.Stop
import com.davils.kaddon.testing.TestHosts
import com.davils.kore.core.outcome.Outcome
import com.davils.krypt.primitive.Crypto
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first

private val serverMessages: List<Message> = listOf(
    Hello(protocol = Protocol.VERSION, token = TOKEN),
    Ready(protocol = Protocol.VERSION, version = SERVER_VERSION),
    Load(part = 0, total = 1, digest = filled(size = Limits.DIGEST_BYTES), bytes = filled(size = 1)),
    Settings(emptyMap()),
    Start,
    Stop,
    Health(id = 1),
    Call(id = 1, channel = BLOBS.name, payload = filled(size = 1)),
)

class ServerTest : FunSpec({
    coroutineTestScope = true

    context("a message only a server sends") {
        test("closes the server when its addon process sends it") {
            serverMessages.forEach { message ->
                bench(testCoroutineScheduler) {
                    val (server, peer) = openServer()
                    peer.send(message)
                    peer.receive() shouldBe Bye(ByeReason.Violation)
                    server.state.value shouldBe SessionState.Closed(ByeReason.Violation, isRemote = false)
                }
            }
        }
    }

    context("hostile frames") {
        test("close the server on a frame beyond the limit before it reads the frame") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer()
                peer.sendRaw(hex("FF FF FF FF"))
                peer.receive() shouldBe Bye(ByeReason.Violation)
                settle()
                events.payloads shouldContain RemoteEvent.Violated(
                    role = Role.Server,
                    failure = ProtocolFailure.FrameTooLarge(size = UInt.MAX_VALUE.toLong()),
                    isClosing = true,
                )
                registry.valuesOf("kaddon.remote.violations") shouldBe
                    mapOf(listOf(TestHosts.NAME, "server", "FrameTooLarge") to 1.0)
                server.state.value shouldBe SessionState.Closed(ByeReason.Violation, isRemote = false)
            }
        }

        test("close the server on a frame that is no message") {
            bench(testCoroutineScheduler) {
                val (_, peer) = openServer()
                peer.sendBody(hex("01"))
                peer.receive() shouldBe Bye(ByeReason.Violation)
                settle()
                events.payloads shouldContain RemoteEvent.Violated(
                    role = Role.Server,
                    failure = ProtocolFailure.Malformed(MalformedReason.WrongType, ""),
                    isClosing = true,
                )
            }
        }
    }

    context("a server whose connection ends") {
        test("ends a waiting call with the reason of the addon process") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer()
                val answer = async { server.call(BLOBS, filled(size = 1)) }
                peer.receive().shouldBeInstanceOf<Call>()
                peer.send(Bye(ByeReason.Failed))
                answer.await() shouldBe Outcome.Failure(CallFailure.Closed(ByeReason.Failed))
            }
        }

        test("fails the handshake when the connection ends before Ready") {
            bench(testCoroutineScheduler) {
                val (server, peer) = serverWithPeer()
                peer.send(Hello(protocol = Protocol.VERSION, token = TOKEN))
                peer.close()
                server.accept(TOKEN, SERVER_VERSION) shouldBe
                    Outcome.Failure(ProtocolFailure.Closed(ByeReason.Disconnected))
            }
        }
    }

    context("notifications nobody collects any more") {
        test("are dropped and counted as unrouted") {
            bench(testCoroutineScheduler) {
                val (server, peer) = openServer()
                val first = async(start = CoroutineStart.UNDISPATCHED) { server.notifications(TICKS).first() }
                settle()
                peer.send(Notify(channel = TICKS.name, payload = hex("61")))
                first.await() shouldBe "a"
                settle()
                peer.send(Notify(channel = TICKS.name, payload = hex("62")))
                settle()
                registry.valuesOf("kaddon.remote.dropped") shouldBe
                    mapOf(listOf(TestHosts.NAME, "server", "unrouted") to 1.0)
            }
        }
    }

    context("foreign code") {
        test("never breaks a session when the logger or a codec throws") {
            bench(testCoroutineScheduler) {
                val sessions = pair(
                    serverOptions = {
                        logger = ThrowingLogger()
                        crypto = Crypto()
                    },
                    clientOptions = { logger = ThrowingLogger() },
                )
                val throwing = RemoteChannel(
                    name = BLOBS.name,
                    request = ThrowingCodec(),
                    response = RemoteCodecs.bytes,
                )
                sessions.client.serve(throwing) { request -> request }
                sessions.running()
                sessions.server.call(BLOBS, filled(size = 1)) shouldBe
                    Outcome.Failure(CallFailure.Faulted(FaultCode.Malformed))
                sessions.server.close()
                sessions.server.state.value shouldBe SessionState.Closed(ByeReason.Requested, isRemote = false)
            }
        }
    }
})
