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

import com.davils.kaddon.archive.ArchiveReader
import com.davils.kaddon.archive.archiveReader
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.core.Host
import com.davils.kaddon.process.server.internal.IpcListening
import com.davils.kaddon.process.server.internal.Listening
import com.davils.kaddon.process.server.internal.MISSING_ADDRESSES
import com.davils.kaddon.process.server.internal.MISSING_COMMAND
import com.davils.kaddon.process.server.internal.MISSING_LAUNCHER
import com.davils.kaddon.process.server.internal.MISSING_VERIFIER
import com.davils.kaddon.process.server.internal.Options
import com.davils.knot.process.ProcessLauncher
import com.davils.konnect.ipc.core.access.IpcAccess
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.kheck.Logger
import kotlinx.coroutines.CoroutineDispatcher

/**
 * Describes a [ProcessIsolation] for [processIsolation]. The launcher, the command, the addresses and the verifier
 * are required; a missing one is reported with its code of [ViolationCodes].
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ProcessIsolationBuilder internal constructor(
    private val host: Host,
    private val dispatcher: CoroutineDispatcher,
) : ValidatingBuilder<ProcessIsolation>() {
    private var timeouts: Timeouts? = null

    internal var listening: Listening? = null

    override val subject: String get() = "process isolation"

    /**
     * The launcher that starts the clients; required. Create it in the scope of the host, such as with
     * `processLauncher(host.scope, Dispatchers.IO)`, so that a host that is cancelled ends every process it started,
     * with its descendants.
     *
     * @since 1.0.0
     */
    public var launcher: ProcessLauncher? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The command of a client; required.
     *
     * @since 1.0.0
     */
    public var command: ClientCommand? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The address of a client; required.
     *
     * @since 1.0.0
     */
    public var addresses: ClientAddresses? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Who may connect to the address of a client; [IpcAccess.CURRENT_USER] by default. Allow another user only when
     * the command runs the client as that user, and never allow more.
     *
     * @since 1.0.0
     */
    public var access: IpcAccess = IpcAccess.CURRENT_USER
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The verifier of every archive, in the host; required. There is no default that accepts every archive.
     *
     * @since 1.0.0
     */
    public var verifier: ArchiveVerifier? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The reader of every archive, or `null` for a reader with the default limits that publishes on the events of the
     * host.
     *
     * @since 1.0.0
     */
    public var reader: ArchiveReader? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The restart policy, or `null` for [RestartPolicy.backoff] with its defaults.
     *
     * @since 1.0.0
     */
    public var restart: RestartPolicy? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The logger; [Logger.None] by default.
     *
     * @since 1.0.0
     */
    public var logger: Logger = Logger.None
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Declares the timeouts; [Timeouts.DEFAULT] applies without this block.
     *
     * @param block the timeouts.
     * @since 1.0.0
     */
    public fun timeouts(block: TimeoutsBuilder.() -> Unit) {
        timeouts = nested(TimeoutsBuilder(), ::timeouts, block)
    }

    override fun assemble(): ProcessIsolation = ProcessIsolation(
        verifier = verifier ?: MISSING_VERIFIER,
        reader = reader ?: defaultReader(),
        options = Options(
            host = host,
            launcher = launcher ?: MISSING_LAUNCHER,
            command = command ?: MISSING_COMMAND,
            addresses = addresses ?: MISSING_ADDRESSES,
            access = access,
            restart = restart ?: RestartPolicy.backoff(host),
            timeouts = timeouts ?: Timeouts.DEFAULT,
            listening = listening ?: IpcListening(dispatcher),
            logger = logger,
        ),
    )

    private fun defaultReader(): ArchiveReader {
        val events = host.events
        val logged = logger
        return archiveReader {
            this.events = events
            logger = logged
        }
    }
}
