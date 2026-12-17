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

import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.verification.SignedArchiveVerifier
import com.davils.kaddon.archive.verification.TrustAnchors
import com.davils.kaddon.core.Host
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.process.server.ClientAddresses
import com.davils.kaddon.process.server.ClientCommand
import com.davils.kaddon.process.server.ProcessEvent
import com.davils.kaddon.process.server.ProcessFailure
import com.davils.kaddon.process.server.ProcessIsolation
import com.davils.kaddon.process.server.ProcessIsolationBuilder
import com.davils.kaddon.process.server.ProcessLoadFailure
import com.davils.kaddon.process.server.RemoteAddon
import com.davils.kaddon.process.server.RestartPolicy
import com.davils.kaddon.process.server.processIsolation
import com.davils.kaddon.testing.TestArchives
import com.davils.kaddon.testing.TestManifests
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.testHost
import com.davils.knot.environment.environment
import com.davils.knot.process.Command
import com.davils.knot.process.command
import com.davils.knot.process.processLauncher
import com.davils.konfetti.testing.EventRecorder
import com.davils.konnect.ipc.core.address.IpcAddress
import com.davils.konnect.ipc.core.address.IpcName
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.random.SecureEntropy
import com.davils.krypt.core.encoding.Hex
import com.davils.krypt.x509.path.TrustAnchor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.io.bytestring.ByteString
import java.io.File
import kotlin.jvm.optionals.getOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val CLIENT: String = "com.davils.kaddon.process.client.Client"
private const val RUNTIME_DIRECTORY: String = "XDG_RUNTIME_DIR"
private const val NAME_BYTES: Int = 8

internal class Harness(
    val host: Host,
    val isolation: ProcessIsolation,
    val archives: TestArchives,
    val events: EventRecorder<ProcessEvent>,
) {
    suspend fun archive(): ByteString {
        val manifest = TestManifests.manifest(ECHO_ID) {
            entry = "$ECHO_ID.Entry"
            isolation = Isolation.Process
        }
        val entries = mapOf(entryOf(manifest.entry) to entryClass(name = manifest.entry, id = ECHO_ID))
        return archives.sign(archive = archives.archive(manifest, entries), signer = archives.trusted)
    }

    suspend fun load(): Outcome<RemoteAddon, ProcessLoadFailure> = isolation.load(ArchiveSource.of(archive()))

    suspend fun loaded(): RemoteAddon {
        val loaded = load()
        return checkNotNull(loaded.getOrNull()) { "Not loaded: $loaded" }
    }

    fun losses(): List<ProcessFailure> {
        val lost = events.payloads.filterIsInstance<ProcessEvent.Lost>()
        return lost.map { event -> event.failure }
    }

    suspend fun awaitEvent(predicate: (ProcessEvent) -> Boolean): ProcessEvent = withTimeout(1.minutes) {
        while (events.payloads.none(predicate)) delay(20.milliseconds)
        events.payloads.first(predicate)
    }
}

internal fun clients(): List<ProcessHandle> {
    val java = javaExecutable()
    val children = ProcessHandle.current().children()
    val clients = children.filter { child -> commandOf(child) == java }
    return clients.toList()
}

private fun commandOf(process: ProcessHandle): String? {
    val info = process.info()
    return info.command().getOrNull()
}

private fun javaExecutable(): String = checkNotNull(commandOf(ProcessHandle.current())) { "No java" }

internal suspend fun awaitEnded(processes: List<ProcessHandle>) {
    withTimeout(30.seconds) {
        while (processes.any(ProcessHandle::isAlive)) delay(20.milliseconds)
    }
}

internal fun freshAddress(): IpcAddress {
    val suffix = Hex.encode(ByteString(SecureEntropy.nextBytes(NAME_BYTES)))
    return IpcAddress.Named(checkNotNull(IpcName.parseOrNull("kaddon-it-$suffix")) { "Not a name" })
}

internal fun clientCommand(): Command {
    val java = javaExecutable()
    val paths = listOfNotNull(System.getProperty("java.class.path"), System.getProperty("jdk.module.path"))
    val runtime = System.getenv(RUNTIME_DIRECTORY)
    return command(java) {
        arguments("-cp", paths.joinToString(File.pathSeparator), "-XX:TieredStopAtLevel=1", "-Xshare:auto", CLIENT)
        environment = environment {
            runtime?.let { directory -> variable(name = RUNTIME_DIRECTORY, value = directory) }
        }
        timeout = 5.minutes
    }
}

internal suspend fun withIsolation(
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    io: CoroutineDispatcher = Dispatchers.IO,
    configure: ProcessIsolationBuilder.() -> Unit = {},
    block: suspend Harness.() -> Unit,
) {
    val scope = CoroutineScope(SupervisorJob() + dispatcher)
    try {
        val host = testHost(scope) {}
        val _ = host.start()
        val events = recorderOf(scope, host.events, ProcessEvent.TOPIC)
        val archives = TestArchives.create()
        val isolation = processIsolation(host = host, dispatcher = io) {
            launcher = processLauncher(host.scope, io)
            command = ClientCommand { _ -> clientCommand() }
            addresses = ClientAddresses { _ -> freshAddress() }
            verifier = SignedArchiveVerifier(
                anchors = TrustAnchors.of(listOf(TrustAnchor.of(archives.anchor))),
                revocation = null,
            )
            restart = RestartPolicy.backoff(host = host, maxRestarts = 2, initial = 100.milliseconds)
            timeouts {
                call = 2.seconds
                heartbeat = 1.seconds
                stop = 5.seconds
            }
            configure()
        }
        Harness(host = host, isolation = isolation, archives = archives, events = events).block()
    } finally {
        scope.cancel()
    }
}
