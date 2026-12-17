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

package com.davils.kaddon.remote.fixture

import com.davils.kaddon.remote.Protocol
import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.channel.NotificationChannel
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.channel.RemoteCodecs
import com.davils.kaddon.remote.message.Hello
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.message.Settings
import com.davils.kaddon.remote.message.Start
import com.davils.kaddon.remote.message.Started
import com.davils.kaddon.remote.session.ClientSession
import com.davils.kaddon.remote.session.ServerSession
import com.davils.kaddon.remote.session.SessionOptionsBuilder
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.version.SemanticVersion
import com.davils.krypt.core.algorithm.DigestAlgorithm
import com.davils.krypt.primitive.Crypto
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.io.bytestring.ByteString

internal val TOKEN: ByteString = filled(size = 32, value = 7)

internal val SERVER_VERSION: SemanticVersion = SemanticVersion(major = 2, minor = 4, patch = 1)

internal val SETTINGS: Map<String, String> = mapOf("billing.currency" to "EUR", "billing.secret" to "s3cr3t")

internal class Sessions(val server: ServerSession, val client: ClientSession)

internal suspend fun Sessions.open(): Ready = coroutineScope {
    val accepted = async { server.accept(TOKEN, SERVER_VERSION) }
    val ready = client.hello(TOKEN)
    accepted.await() shouldBe Outcome.Success(Unit)
    ready.shouldBeInstanceOf<Outcome.Success<Ready>>().value
}

internal suspend fun Sessions.running(archive: ByteString = filled(size = 100)) {
    open()
    server.load(archive) shouldBe Outcome.Success(Unit)
    client.archive().shouldBeInstanceOf<Outcome.Success<*>>()
    server.configure(SETTINGS) shouldBe Outcome.Success(Unit)
    client.settings() shouldBe Outcome.Success(SETTINGS)
    coroutineScope {
        val started = async { server.start() }
        client.awaitStart() shouldBe Outcome.Success(Unit)
        client.started() shouldBe Outcome.Success(Unit)
        started.await() shouldBe Outcome.Success(Unit)
    }
}

internal val ECHO: RemoteChannel<String, String> =
    RemoteChannel(name = ChannelName("test.echo"), request = RemoteCodecs.text(), response = RemoteCodecs.text())

internal val BLOBS: RemoteChannel<ByteString, ByteString> =
    RemoteChannel(name = ChannelName("test.echo"), request = RemoteCodecs.bytes, response = RemoteCodecs.bytes)

internal val TICKS: NotificationChannel<String> = NotificationChannel(ChannelName("test.ticks"), RemoteCodecs.text())

internal suspend fun Bench.openServer(block: SessionOptionsBuilder.() -> Unit = {}): Pair<ServerSession, RawPeer> =
    coroutineScope {
        val (session, peer) = serverWithPeer(block)
        val accepted = async { session.accept(TOKEN, SERVER_VERSION) }
        peer.send(Hello(protocol = Protocol.VERSION, token = TOKEN))
        accepted.await() shouldBe Outcome.Success(Unit)
        peer.receive().shouldBeInstanceOf<Ready>()
        session to peer
    }

internal suspend fun Bench.openClient(block: SessionOptionsBuilder.() -> Unit = {}): Pair<ClientSession, RawPeer> =
    coroutineScope {
        val (session, peer) = clientWithPeer(block)
        val ready = async { session.hello(TOKEN) }
        peer.receive().shouldBeInstanceOf<Hello>()
        peer.send(Ready(protocol = Protocol.VERSION, version = SERVER_VERSION))
        ready.await().shouldBeInstanceOf<Outcome.Success<Ready>>()
        session to peer
    }

internal suspend fun Bench.runningClient(block: SessionOptionsBuilder.() -> Unit = {}): Pair<ClientSession, RawPeer> {
    val (session, peer) = openClient(block)
    val archive = filled(1)
    val digest = Crypto().digests.digest(data = archive, algorithm = DigestAlgorithm.Sha256)
    peer.send(Load(part = 0, total = 1, digest = digest, bytes = archive))
    peer.send(Settings(emptyMap()))
    peer.send(Start)
    session.awaitStart() shouldBe Outcome.Success(Unit)
    session.started() shouldBe Outcome.Success(Unit)
    peer.receive() shouldBe Started
    return session to peer
}
