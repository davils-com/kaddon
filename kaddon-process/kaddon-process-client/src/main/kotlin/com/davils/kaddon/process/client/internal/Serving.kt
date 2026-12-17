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

package com.davils.kaddon.process.client.internal

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.core.Host
import com.davils.kaddon.core.addon.SettingsProvider
import com.davils.kaddon.core.kaddon
import com.davils.kaddon.loader.archiveLoader
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.process.client.ClientConfiguration
import com.davils.kaddon.process.client.Limits
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.session.ClientSession
import com.davils.kaddon.remote.session.Connection
import com.davils.kaddon.remote.session.ReceivedArchive
import com.davils.kaddon.remote.session.SessionState
import com.davils.kaddon.remote.session.clientSession
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.kheck.LoggerName
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.bytestring.ByteString

private const val WIRE: String = "kaddon-client-wire"
private const val LOCAL: String = "kaddon-client"
private const val CHANNEL_PACKAGES: String = "com.davils.kaddon.process.client.channel"
private const val REMOTE_PACKAGES: String = "com.davils.kaddon.remote.channel"
private const val BYTES_PACKAGES: String = "kotlinx.io.bytestring"
private val WIRE_VERSION: SemanticVersion = SemanticVersion(major = 1, minor = 0, patch = 0)

internal class Serving(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    private val configuration: ClientConfiguration,
    connection: Connection,
) {
    private val records: Channel<Log> =
        Channel(capacity = Limits.LOG_BACKLOG, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val wire: Host = kaddon(scope = scope, dispatcher = dispatcher) {
        identity {
            name = WIRE
            version = WIRE_VERSION
        }
    }
    private val session: ClientSession = clientSession(host = wire, connection = connection)
    private val logger: ForwardingLogger =
        ForwardingLogger(name = LoggerName.ROOT, threshold = configuration.level, records = records)
    private val log: ClientLog = ClientLog(logger)
    private val forwarding: Job = scope.launch {
        for (record in records) {
            val _ = session.log(record)
        }
    }

    suspend fun serve(token: ByteString) {
        try {
            served(token)
        } finally {
            withContext(NonCancellable) { closed() }
        }
    }

    private suspend fun served(token: ByteString) {
        val received = received(token) ?: return
        val local = localHost(received)
        try {
            running(local = local, archive = received.archive)
        } finally {
            withContext(NonCancellable) { local.stop() }
        }
    }

    private suspend fun received(token: ByteString): Received? {
        val ready = session.hello(token).getOrNull() ?: return null
        val archive = session.archive().getOrNull()
        return archive?.let { found -> configured(ready = ready, archive = found) }
    }

    private suspend fun configured(ready: Ready, archive: ReceivedArchive): Received? {
        val settings = session.settings().getOrNull() ?: return null
        val received = Received(ready = ready, archive = archive, settings = settings)
        return received.takeIf { _ -> session.awaitStart() is Outcome.Success }
    }

    private suspend fun running(local: Local, archive: ReceivedArchive) {
        val failure = loaded(local = local, archive = archive)
        if (failure != null) return failed(failure)
        local.board.serve(session)
        session.health { local.host.health().status }
        val _ = session.started()
        local.board.publish(session = session, scope = scope)
        if (session.awaitStop() !is Outcome.Success) return
        local.stop()
        val _ = session.stopped()
    }

    private suspend fun loaded(local: Local, archive: ReceivedArchive): Any? {
        val _ = local.host.start()
        val loader = archiveLoader(local.host) {
            verifier = configuration.verifier(ArchiveDigest.of(archive.digest))
            isolation = Isolation.Process
            logger = this@Serving.logger
            visibility { shared { sharedPackages().forEach(::share) } }
        }
        return loader.load(ArchiveSource.of(archive.bytes)).failureOrNull()
    }

    private suspend fun failed(failure: Any) {
        log.notStarted(failure)
        records.close()
        val _ = withTimeoutOrNull(Limits.CLOSE_TIMEOUT) { forwarding.join() }
        session.close(ByeReason.Failed)
    }

    private fun sharedPackages(): Set<String> =
        configuration.sharedPackages + setOf(CHANNEL_PACKAGES, REMOTE_PACKAGES, BYTES_PACKAGES)

    private fun localHost(received: Received): Local {
        val board = Board()
        val host = kaddon(scope = scope, dispatcher = dispatcher) {
            identity {
                name = LOCAL
                version = received.ready.version
            }
            settings(received.provider())
            logger = this@Serving.logger
            install(board.addon)
        }
        return Local(host = host, board = board)
    }

    private suspend fun closed() {
        val _ = withTimeoutOrNull(Limits.CLOSE_TIMEOUT) {
            session.state.first { state -> state is SessionState.Closed }
        }
        session.close()
        records.close()
    }

    private class Local(val host: Host, val board: Board) {
        suspend fun stop() {
            val _ = host.stop()
        }
    }

    private class Received(val ready: Ready, val archive: ReceivedArchive, private val settings: Map<String, String>) {
        fun provider(): SettingsProvider = SettingsProvider { _ -> MapSettings(settings) }
    }
}
