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

import com.davils.kaddon.core.Host
import com.davils.kaddon.process.server.ClientAddresses
import com.davils.kaddon.process.server.ClientCommand
import com.davils.kaddon.process.server.ProcessEvent
import com.davils.kaddon.process.server.RestartPolicy
import com.davils.kaddon.process.server.Timeouts
import com.davils.knot.process.ProcessLauncher
import com.davils.konfetti.core.publish.Emitter
import com.davils.konnect.ipc.core.access.IpcAccess
import com.davils.kore.core.failure.isolated
import com.davils.kore.kheck.Logger

internal class Options(
    val host: Host,
    val launcher: ProcessLauncher,
    val command: ClientCommand,
    val addresses: ClientAddresses,
    val access: IpcAccess,
    val restart: RestartPolicy,
    val timeouts: Timeouts,
    val listening: Listening,
    val logger: Logger,
) {
    val log: ProcessLog = ProcessLog(logger)

    private val emitter: Emitter<ProcessEvent> = Emitter(host.events, ProcessEvent.TOPIC)

    fun emit(event: ProcessEvent) {
        val _ = isolated { emitter.emit { event } }
    }
}
