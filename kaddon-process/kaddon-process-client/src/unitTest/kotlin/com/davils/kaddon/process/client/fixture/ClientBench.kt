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

package com.davils.kaddon.process.client.fixture

import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.process.client.ClientConfiguration
import com.davils.kaddon.process.client.ClientEnvironment
import com.davils.kaddon.process.client.internal.ClientRun
import com.davils.kaddon.process.client.internal.Connector
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.session.ServerSession
import com.davils.kaddon.remote.session.SessionState
import com.davils.kaddon.remote.session.serverSession
import com.davils.kaddon.testing.TestArchives
import com.davils.kaddon.testing.TestManifests
import com.davils.kaddon.testing.testHost
import com.davils.kore.core.version.SemanticVersion
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration.Companion.seconds

internal val TOKEN: ByteString = ByteString(ByteArray(size = 32) { _ -> 7 })

internal val SERVER_VERSION: SemanticVersion = SemanticVersion(major = 2, minor = 4, patch = 1)

internal const val ADDRESS: String = "user:kaddon-client-test"

internal class ClientBench(val session: ServerSession, val archives: TestArchives, private val run: Job) {
    suspend fun ended() {
        withTimeout(10.seconds) { run.join() }
    }

    suspend fun messages(): List<String> {
        val logs = session.logs
        return logs.map { record -> record.message }.toList()
    }

    suspend fun firstLogger(): String {
        val logs = session.logs
        return logs.first().logger
    }

    fun closedReason(): ByeReason? {
        val closed = session.state.value as? SessionState.Closed
        return closed?.reason
    }
}

internal fun clientRun(
    variables: Map<String, String>,
    connector: Connector,
    configuration: ClientConfiguration = ClientConfiguration.Default,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): ClientRun = ClientRun(
    variables = variables::get,
    connector = connector,
    configuration = configuration,
    dispatcher = dispatcher,
)

internal fun serverVariables(): Map<String, String> = mapOf(
    ClientEnvironment.TOKEN to ClientEnvironment.tokenText(TOKEN),
    ClientEnvironment.ADDRESS to ADDRESS,
)

internal suspend fun withClient(
    configuration: ClientConfiguration = FixtureConfiguration(),
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    block: suspend ClientBench.() -> Unit,
) {
    val scope = CoroutineScope(SupervisorJob() + dispatcher)
    try {
        val host = testHost(scope) {}
        val (near, far) = connectionPair()
        val session = serverSession(host = host, connection = near)
        val run = clientRun(
            variables = serverVariables(),
            connector = Connector { _ -> far },
            configuration = configuration,
            dispatcher = dispatcher,
        )
        val job = scope.launch { run.run() }
        ClientBench(session = session, archives = TestArchives.create(), run = job).block()
    } finally {
        scope.cancel()
    }
}

internal fun ClientBench.archiveOf(id: String): ByteString {
    Probes.register(id) { echoAddon(id) }
    val manifest = TestManifests.manifest(id) {
        entry = "$id.Entry"
        isolation = Isolation.Process
    }
    return archives.archive(manifest, mapOf(entryOf(manifest.entry) to entryClass(name = manifest.entry, id = id)))
}
