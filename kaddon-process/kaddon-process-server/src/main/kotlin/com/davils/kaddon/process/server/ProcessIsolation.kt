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

package com.davils.kaddon.process.server

import com.davils.kaddon.archive.Archive
import com.davils.kaddon.archive.ArchiveReader
import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.archive.verification.Verification
import com.davils.kaddon.core.Host
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.Settings
import com.davils.kaddon.process.server.internal.Launching
import com.davils.kaddon.process.server.internal.Life
import com.davils.kaddon.process.server.internal.MISSING_ADDRESSES
import com.davils.kaddon.process.server.internal.MISSING_COMMAND
import com.davils.kaddon.process.server.internal.MISSING_LAUNCHER
import com.davils.kaddon.process.server.internal.MISSING_VERIFIER
import com.davils.kaddon.process.server.internal.Options
import com.davils.kaddon.process.server.internal.Supervisor
import com.davils.kaddon.process.server.internal.valuesOf
import com.davils.knot.process.ProcessLauncher
import com.davils.konnect.ipc.core.access.IpcAccess
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map
import com.davils.kore.core.outcome.mapFailure
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads addon archives into processes of their own and stands in [host] for each with a proxy addon, made by
 * [processIsolation].
 *
 * [load] reads the archive with [reader] and verifies it with [verifier] in the host, then starts the client of
 * `kaddon-process-client` through the process launcher with the command of the application. It binds an address that
 * only [access] may reach, hands the client a fresh one-time token of 32 random bytes through its environment, never
 * its arguments, accepts exactly one connection and closes the address, and checks the token of the client in constant
 * time during the handshake of `kaddon-remote`. It then sends the archive and the settings, starts the addon and loads
 * a proxy addon with the id of the addon into [host], whose instance is a [RemoteAddon].
 *
 * While the addon runs, the server sends a heartbeat every [Timeouts.heartbeat]. A heartbeat without an answer within
 * [Timeouts.health], a closed session or an ended process count as a lost process: the session is closed, the process
 * tree is ended, the scope of the proxy addon fails with [ProcessFailedException], so the host publishes
 * [com.davils.kaddon.core.addon.AddonEvent.Failed], and the [RestartPolicy] starts new processes, each with a fresh
 * token, or gives the addon up. Once a new process started the addon, the proxy addon recovers through
 * [com.davils.kaddon.core.addon.AddonContext.recovered], so the host publishes
 * [com.davils.kaddon.core.addon.AddonEvent.Recovered] and counts it as running and healthy again. Unloading the proxy
 * addon or stopping the host stops the addon in its process, closes the session and waits [Timeouts.stop] for the
 * process to end before it ends the process tree through Knot; a host that is cancelled without stopping ends the
 * process tree at once. The standard output and error of a process are drained and counted, never read; log records the
 * client forwards are logged as bounded, escaped text.
 *
 * A process is not a sandbox of the operating system: the client runs as the user of the host. See `SECURITY.md` for
 * what process isolation guarantees and what the application adds.
 *
 * Thread-safe.
 *
 * @property verifier the verifier of every archive, in the host.
 * @property reader the reader of every archive.
 * @since 1.0.0
 */
public class ProcessIsolation internal constructor(
    public val verifier: ArchiveVerifier,
    public val reader: ArchiveReader,
    private val options: Options,
) : Validatable {
    private val loading: MutableSet<AddonId> = ConcurrentHashMap.newKeySet()

    /**
     * The host the proxy addons are loaded into.
     *
     * @since 1.0.0
     */
    public val host: Host get() = options.host

    /**
     * The launcher that starts the clients.
     *
     * @since 1.0.0
     */
    public val launcher: ProcessLauncher get() = options.launcher

    /**
     * The command of a client.
     *
     * @since 1.0.0
     */
    public val command: ClientCommand get() = options.command

    /**
     * The address of a client.
     *
     * @since 1.0.0
     */
    public val addresses: ClientAddresses get() = options.addresses

    /**
     * Who may connect to the address of a client.
     *
     * @since 1.0.0
     */
    public val access: IpcAccess get() = options.access

    /**
     * The restart policy.
     *
     * @since 1.0.0
     */
    public val restart: RestartPolicy get() = options.restart

    /**
     * The timeouts.
     *
     * @since 1.0.0
     */
    public val timeouts: Timeouts get() = options.timeouts

    /**
     * Loads the addon of the archive [source] into a process of its own, with [settings] as its settings.
     *
     * @param source the archive.
     * @param settings the settings of the addon, within the limits of `kaddon-remote`.
     * @return the instance of the proxy addon, or why the addon was not loaded; a failure leaves no process behind.
     * @since 1.0.0
     */
    public suspend fun load(
        source: ArchiveSource,
        settings: Settings = Settings.Empty,
    ): Outcome<RemoteAddon, ProcessLoadFailure> {
        val archive: Outcome<Archive, ProcessLoadFailure> =
            reader.read(source).mapFailure(ProcessLoadFailure::Unreadable)
        val launching = archive.flatMap { found -> verified(archive = found, settings = settings) }
        return launching.flatMap { found -> claimed(found) }
    }

    override fun ValidationScope.validate() {
        if (launcher === MISSING_LAUNCHER) fail(::launcher, REQUIRED, ViolationCodes.MISSING_LAUNCHER)
        if (command === MISSING_COMMAND) fail(::command, REQUIRED, ViolationCodes.MISSING_COMMAND)
        if (addresses === MISSING_ADDRESSES) fail(::addresses, REQUIRED, ViolationCodes.MISSING_ADDRESSES)
        if (verifier === MISSING_VERIFIER) fail(::verifier, REQUIRED, ViolationCodes.MISSING_VERIFIER)
    }

    /**
     * Shows the host, the verifier and the timeouts.
     *
     * @return the process isolation as text.
     * @since 1.0.0
     */
    override fun toString(): String = "ProcessIsolation(host=${host.identity.name}, verifier=$verifier, $timeouts)"

    private suspend fun verified(archive: Archive, settings: Settings): Outcome<Launching, ProcessLoadFailure> {
        val verified: Outcome<Verification, ProcessLoadFailure> =
            reader.verify(archive, verifier).mapFailure(ProcessLoadFailure::Unverified)
        return verified.flatMap { _ -> launchingOf(archive = archive, settings = settings) }
    }

    private fun launchingOf(archive: Archive, settings: Settings): Outcome<Launching, ProcessLoadFailure> {
        val values = valuesOf(settings) ?: return Outcome.Failure(ProcessLoadFailure.InvalidSettings)
        val id = archive.manifest.id
        return Outcome.Success(Launching(options = options, id = id, archive = archive.bytes, settings = values))
    }

    private suspend fun claimed(launching: Launching): Outcome<RemoteAddon, ProcessLoadFailure> {
        if (!loading.add(launching.id)) return Outcome.Failure(ProcessLoadFailure.Busy)
        try {
            return loaded(launching)
        } finally {
            loading.remove(launching.id)
        }
    }

    private suspend fun loaded(launching: Launching): Outcome<RemoteAddon, ProcessLoadFailure> {
        val first: Outcome<Life, ProcessLoadFailure> = launching.launch().mapFailure(ProcessLoadFailure::NotStarted)
        return first.flatMap { life -> adopted(launching = launching, life = life) }
    }

    private suspend fun adopted(launching: Launching, life: Life): Outcome<RemoteAddon, ProcessLoadFailure> {
        val supervisor = Supervisor(options = options, launching = launching, first = life)
        val loaded = host.load(addon = supervisor.addon, origin = supervisor.origin)
        return loaded.map { _ -> supervisor.remote }.mapFailure(ProcessLoadFailure::NotLoaded)
    }

    private companion object {
        private const val REQUIRED: String = "is required"
    }
}
