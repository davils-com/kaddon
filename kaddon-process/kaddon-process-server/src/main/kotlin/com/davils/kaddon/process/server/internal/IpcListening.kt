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

import com.davils.konnect.ipc.core.access.IpcAccess
import com.davils.konnect.ipc.core.address.IpcAddress
import com.davils.konnect.ipc.server.ipcServer
import com.davils.konnect.ipc.server.outcome.IpcBindResult
import kotlinx.coroutines.CoroutineDispatcher

internal class IpcListening(private val dispatcher: CoroutineDispatcher) : Listening {
    override suspend fun bind(address: IpcAddress, access: IpcAccess): Listener? {
        val server = ipcServer(dispatcher) {
            this.address = address
            this.access = access
            maxConnections = 1
        }
        if (server.bind() == IpcBindResult.Bound) return IpcListener(server)
        server.close()
        return null
    }
}
