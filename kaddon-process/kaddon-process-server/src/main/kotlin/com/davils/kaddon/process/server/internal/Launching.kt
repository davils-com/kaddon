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

package com.davils.kaddon.process.server.internal

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.process.client.ClientEnvironment
import com.davils.kaddon.process.client.Limits
import com.davils.kaddon.process.server.ProcessFailure
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.session.Connection
import com.davils.kaddon.remote.session.ServerSession
import com.davils.kaddon.remote.session.serverSession
import com.davils.knot.environment.environment
import com.davils.knot.process.Command
import com.davils.knot.process.ProcessStream
import com.davils.knot.process.RunningProcess
import com.davils.knot.process.command
import com.davils.konnect.ipc.core.address.IpcAddress
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.random.SecureEntropy
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.bytestring.ByteString

internal class Launching(
    private val options: Options,
    val id: AddonId,
    private val archive: ByteString,
    private val settings: Map<String, String>,
) {
    val relay: Relay = Relay()

    suspend fun launch(): Outcome<Life, ProcessFailure> {
        val token = ByteString(SecureEntropy.nextBytes(Limits.TOKEN_BYTES))
        val address = options.addresses.addressFor(id)
        val listener = options.listening.bind(address = address, access = options.access)
            ?: return Outcome.Failure(ProcessFailure.Unreachable)
        val attempt = Attempt()
        try {
            val launched = launched(listener = listener, address = address, token = token, attempt = attempt)
            attempt.isHandedOver = launched is Outcome.Success
            return launched
        } finally {
            listener.close()
            withContext(NonCancellable) { attempt.abandon() }
        }
    }

    private suspend fun launched(
        listener: Listener,
        address: IpcAddress,
        token: ByteString,
        attempt: Attempt,
    ): Outcome<Life, ProcessFailure> {
        val process = options.launcher.start(commandOf(token = token, address = address))
        attempt.process = process
        options.host.scope.launch { drained(process) }
        val connection = accepted(listener = listener, process = process)
        return connection.flatMap { accepted ->
            listener.close()
            opened(connection = accepted, process = process, token = token, attempt = attempt)
        }
    }

    private suspend fun opened(
        connection: Connection,
        process: RunningProcess,
        token: ByteString,
        attempt: Attempt,
    ): Outcome<Life, ProcessFailure> {
        val session = sessionOf(connection)
        attempt.session = session
        relay.opened(session)
        options.host.scope.launch(start = CoroutineStart.UNDISPATCHED) {
            session.logs.collect { record -> options.log.forwarded(id, record) }
        }
        val refusal = session.accept(token = token, version = options.host.identity.version).failureOrNull()
        val failure = refusal?.let(ProcessFailure::Refused) ?: rejectionOf(session)
        if (failure != null) return Outcome.Failure(failure)
        return Outcome.Success(Life(process = process, session = session, timeouts = options.timeouts))
    }

    private suspend fun rejectionOf(session: ServerSession): ProcessFailure? {
        val steps = listOf(session.load(archive), session.configure(settings), session.start())
        val rejection = steps.firstNotNullOfOrNull { step -> step.failureOrNull() }
        return rejection?.let(ProcessFailure::Rejected)
    }

    private suspend fun accepted(listener: Listener, process: RunningProcess): Outcome<Connection, ProcessFailure> {
        val accepted = withTimeoutOrNull(options.timeouts.handshake) {
            race<Outcome<Connection, ProcessFailure>>(
                { listener.accept()?.let { connection -> Outcome.Success(connection) } ?: NOT_CONNECTED },
                { Outcome.Failure(Life.exitedOf(process.await())) },
            )
        }
        return accepted ?: NOT_CONNECTED
    }

    private fun sessionOf(connection: Connection): ServerSession {
        val timeouts = options.timeouts
        return serverSession(host = options.host, connection = connection) {
            logger = options.logger
            timeouts {
                handshake = timeouts.handshake
                call = timeouts.call
                start = timeouts.start
                stop = timeouts.stop
                health = timeouts.health
            }
        }
    }

    private fun commandOf(token: ByteString, address: IpcAddress): Command {
        val base = options.command.commandFor(id)
        val variables = environment(base.environment) {
            variable(name = ClientEnvironment.TOKEN, value = ClientEnvironment.tokenText(token))
            variable(name = ClientEnvironment.ADDRESS, value = ClientEnvironment.addressText(address))
        }
        return command(base.executable) {
            arguments(base.arguments)
            workingDirectory = base.workingDirectory
            environment = variables
            input = base.input
            timeout = base.timeout
            outputLimit = base.outputLimit
        }
    }

    private suspend fun drained(process: RunningProcess) {
        var output = 0L
        var error = 0L
        process.output.collect { chunk ->
            when (chunk.stream) {
                ProcessStream.Output -> output += chunk.bytes.size
                ProcessStream.Error -> error += chunk.bytes.size
            }
        }
        options.log.wrote(addon = id, output = output, error = error)
    }

    private class Attempt {
        var process: RunningProcess? = null
        var session: ServerSession? = null
        var isHandedOver: Boolean = false

        suspend fun abandon() {
            if (isHandedOver) return
            session?.close(ByeReason.Failed)
            process?.terminate()
        }
    }

    private companion object {
        private val NOT_CONNECTED: Outcome<Connection, ProcessFailure> = Outcome.Failure(ProcessFailure.NotConnected)
    }
}
