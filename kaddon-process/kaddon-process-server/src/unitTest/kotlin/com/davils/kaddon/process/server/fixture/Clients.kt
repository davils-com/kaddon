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

package com.davils.kaddon.process.server.fixture

import com.davils.kaddon.core.Host
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.process.client.ClientEnvironment
import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.channel.NotificationChannel
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.channel.RemoteCodecs
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.remote.session.ClientSession
import com.davils.kaddon.remote.session.clientSession
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal const val EXIT_CODE: Int = 3

internal val ECHO: RemoteChannel<String, String> =
    RemoteChannel(name = ChannelName("test.echo"), request = RemoteCodecs.text(), response = RemoteCodecs.text())

private const val NO_TOKEN: String = "No token"

internal val TICKS: NotificationChannel<String> = NotificationChannel(ChannelName("test.ticks"), RemoteCodecs.text())

internal class Clients(private val host: Host, private val wire: Wire) {
    val serving: ClientScript = ClientScript { process -> served(process) { HealthStatus.Up } }

    val degraded: ClientScript = ClientScript { process -> served(process) { HealthStatus.Degraded } }

    val faulty: ClientScript = ClientScript { process -> served(process) { error("failed") } }

    val unresponsive: ClientScript = ClientScript { process -> served(process) { awaitCancellation() } }

    val silent: ClientScript = ClientScript { _ -> awaitCancellation() }

    val exiting: ClientScript = ClientScript { process -> process.exit(EXIT_CODE) }

    val impostor: ClientScript = ClientScript { _ ->
        val session = clientSession(host = host, connection = wire.dial())
        val _ = session.hello(ByteString(ByteArray(size = 32)))
    }

    val leaving: ClientScript = ClientScript { process ->
        val session = opened(process)
        val _ = session.awaitStart()
        val _ = session.started()
        delay(1.seconds)
        session.close()
    }

    val greeting: ClientScript = ClientScript { process ->
        val session = clientSession(host = host, connection = wire.dial())
        val token = process.variable(ClientEnvironment.TOKEN)?.let(ClientEnvironment::tokenOf)
        val _ = session.hello(checkNotNull(token) { NO_TOKEN })
        session.close(ByeReason.Failed)
    }

    val unpacking: ClientScript = ClientScript { process ->
        val session = clientSession(host = host, connection = wire.dial())
        val token = process.variable(ClientEnvironment.TOKEN)?.let(ClientEnvironment::tokenOf)
        val _ = session.hello(checkNotNull(token) { NO_TOKEN })
        val _ = session.archive()
        session.close(ByeReason.Failed)
    }

    val refusing: ClientScript = ClientScript { process ->
        val session = opened(process)
        val _ = session.awaitStart()
        session.close(ByeReason.Failed)
    }

    fun announcing(gate: Deferred<Unit>, words: List<String>): ClientScript = ClientScript { process ->
        val session = running(process)
        gate.await()
        words.forEach { word -> val _ = session.notify(TICKS, word) }
        session.close()
    }

    fun prompt(word: String): ClientScript = ClientScript { process ->
        val session = running(process)
        val _ = session.notify(TICKS, word)
        val _ = session.awaitStop()
        parted(session = session, process = process)
    }

    fun parting(word: String): ClientScript = ClientScript { process ->
        val session = running(process)
        val _ = session.awaitStop()
        val _ = session.notify(TICKS, word)
        parted(session = session, process = process)
    }

    private suspend fun running(process: FakeProcess): ClientSession {
        val session = opened(process)
        session.health { HealthStatus.Up }
        val _ = session.awaitStart()
        val _ = session.started()
        return session
    }

    private suspend fun parted(session: ClientSession, process: FakeProcess) {
        val _ = session.stopped()
        session.close()
        process.exit(0)
    }

    private suspend fun opened(process: FakeProcess): ClientSession {
        val session = clientSession(host = host, connection = wire.dial())
        val token = process.variable(ClientEnvironment.TOKEN)?.let(ClientEnvironment::tokenOf)
        val _ = session.hello(checkNotNull(token) { NO_TOKEN })
        val _ = session.archive()
        val _ = session.settings()
        return session
    }

    private suspend fun served(process: FakeProcess, probe: suspend () -> HealthStatus) {
        val session = opened(process)
        val _ = session.awaitStart()
        session.serve(ECHO) { request -> "echo $request" }
        session.health(probe)
        val _ = session.started()
        val _ = session.log(Log(level = LogLevel.Info, logger = "client", message = "started", fields = emptyMap()))
        val stopping = coroutineScope {
            val ticking = launch { ticked(session) }
            val stopping = session.awaitStop()
            ticking.cancel()
            stopping
        }
        if (stopping is Outcome.Success) {
            val _ = session.stopped()
        }
        session.close()
        process.exit(0)
    }

    private suspend fun ticked(session: ClientSession) {
        while (true) {
            val _ = session.notify(TICKS, "tick")
            delay(100.milliseconds)
        }
    }
}
