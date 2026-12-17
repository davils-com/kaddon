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

package com.davils.kaddon.process.fixture

import com.davils.kaddon.core.Host
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.process.agent.AgentEnvironment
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

internal class Agents(private val host: Host, private val wire: Wire) {
    val serving: AgentScript = AgentScript { process -> served(process) { HealthStatus.Up } }

    val degraded: AgentScript = AgentScript { process -> served(process) { HealthStatus.Degraded } }

    val faulty: AgentScript = AgentScript { process -> served(process) { error("failed") } }

    val unresponsive: AgentScript = AgentScript { process -> served(process) { awaitCancellation() } }

    val silent: AgentScript = AgentScript { _ -> awaitCancellation() }

    val exiting: AgentScript = AgentScript { process -> process.exit(EXIT_CODE) }

    val impostor: AgentScript = AgentScript { _ ->
        val session = clientSession(host = host, connection = wire.dial())
        val _ = session.hello(ByteString(ByteArray(size = 32)))
    }

    val leaving: AgentScript = AgentScript { process ->
        val session = opened(process)
        val _ = session.awaitStart()
        val _ = session.started()
        delay(1.seconds)
        session.close()
    }

    val greeting: AgentScript = AgentScript { process ->
        val session = clientSession(host = host, connection = wire.dial())
        val token = process.variable(AgentEnvironment.TOKEN)?.let(AgentEnvironment::tokenOf)
        val _ = session.hello(checkNotNull(token) { NO_TOKEN })
        session.close(ByeReason.Failed)
    }

    val unpacking: AgentScript = AgentScript { process ->
        val session = clientSession(host = host, connection = wire.dial())
        val token = process.variable(AgentEnvironment.TOKEN)?.let(AgentEnvironment::tokenOf)
        val _ = session.hello(checkNotNull(token) { NO_TOKEN })
        val _ = session.archive()
        session.close(ByeReason.Failed)
    }

    val refusing: AgentScript = AgentScript { process ->
        val session = opened(process)
        val _ = session.awaitStart()
        session.close(ByeReason.Failed)
    }

    private suspend fun opened(process: FakeProcess): ClientSession {
        val session = clientSession(host = host, connection = wire.dial())
        val token = process.variable(AgentEnvironment.TOKEN)?.let(AgentEnvironment::tokenOf)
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
        val _ = session.log(Log(level = LogLevel.Info, logger = "agent", message = "started", fields = emptyMap()))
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
