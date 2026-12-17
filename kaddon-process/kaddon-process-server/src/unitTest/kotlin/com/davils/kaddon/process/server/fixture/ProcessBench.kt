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
import com.davils.kaddon.core.addon.AddonEvent
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.Settings
import com.davils.kaddon.process.server.ClientAddresses
import com.davils.kaddon.process.server.ClientCommand
import com.davils.kaddon.process.server.ProcessEvent
import com.davils.kaddon.process.server.ProcessIsolation
import com.davils.kaddon.process.server.ProcessIsolationBuilder
import com.davils.kaddon.process.server.ProcessLoadFailure
import com.davils.kaddon.process.server.RemoteAddon
import com.davils.kaddon.process.server.processIsolation
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.TestArchives
import com.davils.kaddon.testing.TestManifests
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.testHost
import com.davils.knot.process.command
import com.davils.konfetti.testing.EventRecorder
import com.davils.konfetti.testing.testEventBus
import com.davils.konnect.ipc.core.address.IpcAddress
import com.davils.konnect.ipc.core.address.IpcName
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import com.davils.krypt.x509.path.TrustAnchor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.withContext
import kotlinx.io.bytestring.ByteString

internal const val ECHO_ID: String = "com.acme.echo"

internal val CLIENT_ADDRESS: IpcAddress = IpcAddress.Named(checkNotNull(IpcName.parseOrNull("kaddon-test")) { "" })

internal class ProcessBench(
    val host: Host,
    val wire: Wire,
    val clients: Clients,
    val archives: TestArchives,
    val events: EventRecorder<ProcessEvent>,
    val addonEvents: EventRecorder<AddonEvent>,
    val logger: RecordingLogger,
    val scheduler: TestCoroutineScheduler,
    val scope: CoroutineScope,
) {
    fun settle() {
        scheduler.runCurrent()
    }

    fun launcherOf(vararg scripts: ClientScript): FakeLauncher = FakeLauncher(scope = scope, scripts = scripts.toList())

    fun isolationOf(launcher: FakeLauncher, configure: ProcessIsolationBuilder.() -> Unit = {}): ProcessIsolation =
        processIsolation(host) {
            this.launcher = launcher
            command = ClientCommand { _ -> command("client") { arguments("--serve") } }
            addresses = ClientAddresses { _ -> CLIENT_ADDRESS }
            verifier = SignedArchiveVerifier(
                anchors = TrustAnchors.of(listOf(TrustAnchor.of(archives.anchor))),
                revocation = null,
            )
            logger = this@ProcessBench.logger
            listening = wire
            configure()
        }

    suspend fun archiveOf(id: String = ECHO_ID): ByteString =
        archives.sign(archive = archives.archive(TestManifests.manifest(id)), signer = archives.trusted)

    suspend fun loaded(isolation: ProcessIsolation, id: String = ECHO_ID): RemoteAddon {
        val loaded = isolation.load(ArchiveSource.of(archiveOf(id)))
        return checkNotNull(loaded.getOrNull()) { "Not loaded: $loaded" }
    }

    suspend fun refusal(
        isolation: ProcessIsolation,
        bytes: ByteString,
        settings: Settings = Settings.Empty,
    ): ProcessLoadFailure? {
        val loaded = isolation.load(ArchiveSource.of(bytes), settings)
        return loaded.failureOrNull()
    }

    fun originOfAddon(): String {
        val handle = host.handles.value.single()
        return handle.origin.description
    }

    fun failedAddons(): List<AddonId> {
        val failed = addonEvents.payloads.filterIsInstance<AddonEvent.Failed>()
        return failed.map { event -> event.addon }
    }

    fun messages(): List<String> {
        val records = logger.records
        return records.map { record -> record.message }
    }
}

internal suspend fun processBench(scheduler: TestCoroutineScheduler, block: suspend ProcessBench.() -> Unit) {
    benchOn(scheduler = scheduler, dispatcher = StandardTestDispatcher(scheduler), block = block)
}

internal suspend fun threadedBench(
    scheduler: TestCoroutineScheduler,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    block: suspend ProcessBench.() -> Unit,
) {
    withContext(dispatcher) { benchOn(scheduler = scheduler, dispatcher = dispatcher, block = block) }
}

private suspend fun benchOn(
    scheduler: TestCoroutineScheduler,
    dispatcher: CoroutineDispatcher,
    block: suspend ProcessBench.() -> Unit,
) {
    val context = currentCoroutineContext()
    val scope = CoroutineScope(context.minusKey(Job) + SupervisorJob())
    try {
        val bus = testEventBus(scope)
        val addonEvents = recorderOf(scope, bus, AddonEvent.TOPIC)
        val host = testHost(scope = scope, dispatcher = dispatcher) {
            telemetry {
                events = bus
                timeSource = scheduler.timeSource
            }
        }
        val _ = host.start()
        val wire = Wire()
        val bench = ProcessBench(
            host = host,
            wire = wire,
            clients = Clients(host = host, wire = wire),
            archives = TestArchives.create(),
            events = recorderOf(scope, host.events, ProcessEvent.TOPIC),
            addonEvents = addonEvents,
            logger = RecordingLogger(),
            scheduler = scheduler,
            scope = scope,
        )
        bench.block()
    } finally {
        scope.cancel()
    }
}
