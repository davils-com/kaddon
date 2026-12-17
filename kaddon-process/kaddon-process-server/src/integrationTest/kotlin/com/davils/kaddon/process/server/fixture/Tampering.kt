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

import com.davils.kaddon.process.server.internal.IpcListening
import com.davils.kaddon.process.server.internal.Listener
import com.davils.kaddon.process.server.internal.Listening
import com.davils.konnect.ipc.core.access.IpcAccess
import com.davils.konnect.ipc.core.address.IpcAddress
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

internal class Tampering(private val inner: Listening, private val tamper: Tamper) : Listening {
    override suspend fun bind(address: IpcAddress, access: IpcAccess): Listener? {
        val listener = inner.bind(address = address, access = access)
        return listener?.let { found -> TamperingListener(inner = found, tamper = tamper) }
    }
}

internal fun tampering(tamper: Tamper, io: CoroutineDispatcher = Dispatchers.IO): Listening =
    Tampering(inner = IpcListening(io), tamper = tamper)
