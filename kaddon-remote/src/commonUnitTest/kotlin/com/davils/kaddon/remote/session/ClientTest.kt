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
import com.davils.kaddon.remote.fixture.RawPeer
import com.davils.kaddon.remote.fixture.SERVER_VERSION
import com.davils.kaddon.remote.fixture.TICKS
import com.davils.kaddon.remote.fixture.TOKEN
import com.davils.kaddon.remote.fixture.bench
import com.davils.kaddon.remote.fixture.connectionPair
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.fixture.openClient
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Fault
import com.davils.kaddon.remote.message.FaultCode
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.HealthReply
import com.davils.kaddon.remote.message.Hello
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.Notify
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.message.Reply
import com.davils.kaddon.remote.message.Started
import com.davils.kaddon.remote.message.Stopped
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import com.davils.krypt.core.algorithm.DigestAlgorithm
import com.davils.krypt.primitive.Crypto
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async

private val clientMessages: List<Message> = listOf(
    Hello(protocol = Protocol.VERSION, token = TOKEN),
    Started,
    Stopped,
    HealthReply(id = 1, status = HealthStatus.Up),
    Reply(id = 1, payload = filled(size = 1)),
    Fault(id = 1, code = FaultCode.Busy),
    Notify(channel = TICKS.name, payload = filled(size = 1)),
    Log(level = LogLevel.Info, logger = "addon", message = "", fields = emptyMap()),
)

class ClientTest : FunSpec({
    coroutineTestScope = true

    context("a message only a client sends") {
        test("closes the client when its server sends it") {
            clientMessages.forEach { message ->
                bench(testCoroutineScheduler) {
                    val (client, peer) = openClient()
                    peer.send(message)
                    peer.receive() shouldBe Bye(ByeReason.Violation)
                    client.state.value shouldBe SessionState.Closed(ByeReason.Violation, isRemote = false)
                }
            }
        }
    }

    context("a message before the handshake") {
        test("closes the client when a health check or a call comes before Ready") {
            bench(testCoroutineScheduler) {
                val (near, far) = connectionPair()
                val client = clientSession(host = host, connection = far)
                val peer = RawPeer(near)
                val ready = async { client.hello(TOKEN) }
                peer.receive() shouldBe Hello(protocol = Protocol.VERSION, token = TOKEN)
                peer.send(Health(id = 1))
                peer.receive() shouldBe Bye(ByeReason.Violation)
                ready.await() shouldBe Outcome.Failure(ProtocolFailure.Closed(ByeReason.Violation))
            }
        }

        test("fails the hello when the connection already ended") {
            bench(testCoroutineScheduler) {
                val (client, peer) = clientWithPeer()
                peer.close()
                settle()
                client.hello(TOKEN) shouldBe Outcome.Failure(ProtocolFailure.Closed(ByeReason.Disconnected))
            }
        }
    }

    context("the parts of an archive") {
        test("close the client when a part comes after the archive was complete") {
            bench(testCoroutineScheduler) {
                val (client, peer) = openClient()
                val archive = filled(size = 1)
                val digest = Crypto().digests.digest(data = archive, algorithm = DigestAlgorithm.Sha256)
                peer.send(Load(part = 0, total = 1, digest = digest, bytes = archive))
                client.archive() shouldBe Outcome.Success(ReceivedArchive(bytes = archive, digest = digest))
                peer.send(Load(part = 0, total = 1, digest = digest, bytes = archive))
                peer.receive() shouldBe Bye(ByeReason.Violation)
            }
        }

        test("close the client when a part breaks the order of the parts") {
            bench(testCoroutineScheduler) {
                val (client, peer) = openClient()
                val digest = filled(size = Limits.DIGEST_BYTES)
                peer.send(Load(part = 1, total = 2, digest = digest, bytes = filled(size = 1)))
                client.archive() shouldBe Outcome.Failure(ProtocolFailure.Archive(ArchiveProblem.Gap))
                peer.receive() shouldBe Bye(ByeReason.Violation)
            }
        }
    }

    context("a server whose Ready names its version") {
        test("hands the Ready to the client") {
            bench(testCoroutineScheduler) {
                val (client, peer) = clientWithPeer()
                val ready = async { client.hello(TOKEN) }
                peer.receive()
                peer.send(Ready(protocol = Protocol.VERSION, version = SERVER_VERSION))
                ready.await() shouldBe Outcome.Success(Ready(protocol = Protocol.VERSION, version = SERVER_VERSION))
            }
        }
    }
})
