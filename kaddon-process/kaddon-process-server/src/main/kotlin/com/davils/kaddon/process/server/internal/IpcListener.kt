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

import com.davils.kaddon.remote.session.Connection
import com.davils.konnect.ipc.server.IpcServer
import com.davils.konnect.ipc.server.outcome.IpcAcceptResult

internal class IpcListener(private val server: IpcServer) : Listener {
    override suspend fun accept(): Connection? {
        var result = server.accept()
        while (result is IpcAcceptResult.PeerRejected) result = server.accept()
        val accepted = result as? IpcAcceptResult.Accepted ?: return null
        return IpcStream(accepted.connection)
    }

    override fun close() {
        server.close()
    }
}
