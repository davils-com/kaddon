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

import com.davils.kaddon.process.server.internal.Listener
import com.davils.kaddon.process.server.internal.Listening
import com.davils.kaddon.remote.session.Connection
import com.davils.konnect.ipc.core.access.IpcAccess
import com.davils.konnect.ipc.core.address.IpcAddress
import kotlinx.coroutines.channels.Channel
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

internal class Wire : Listening {
    private val dialed: Channel<Connection> = Channel(Channel.UNLIMITED)

    val isRefusing: AtomicBoolean = AtomicBoolean(false)

    val addresses: MutableList<IpcAddress> = CopyOnWriteArrayList()

    val closes: AtomicInteger = AtomicInteger()

    override suspend fun bind(address: IpcAddress, access: IpcAccess): Listener? {
        addresses += address
        if (isRefusing.get()) return null
        return WireListener(dialed = dialed, closes = closes)
    }

    fun hangUp() {
        val _ = dialed.close()
    }

    fun dial(): Connection {
        val (near, far) = connectionPair()
        val _ = dialed.trySend(near)
        return far
    }
}
