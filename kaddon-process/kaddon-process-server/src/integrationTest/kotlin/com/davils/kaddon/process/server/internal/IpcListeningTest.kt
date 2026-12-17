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

import com.davils.kaddon.process.server.fixture.freshAddress
import com.davils.kaddon.remote.session.Connection
import com.davils.konnect.ipc.client.IpcConnectResult
import com.davils.konnect.ipc.client.ipcClient
import com.davils.konnect.ipc.core.access.IpcAccess
import com.davils.konnect.ipc.core.address.IpcAddress
import com.davils.konnect.ipc.core.connection.IpcConnection
import com.davils.konnect.ipc.core.connection.IpcReadResult
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.io.bytestring.ByteString

private fun listeningOf(io: CoroutineDispatcher = Dispatchers.IO): Listening = IpcListening(io)

private suspend fun bound(listening: Listening, address: IpcAddress): Listener =
    checkNotNull(listening.bind(address, IpcAccess.CURRENT_USER)) { "Not bound" }

private suspend fun dialed(
    listener: Listener,
    address: IpcAddress,
    io: CoroutineDispatcher = Dispatchers.IO,
): Pair<Connection, IpcConnection> = coroutineScope {
    val accepted = async { checkNotNull(listener.accept()) { "Not accepted" } }
    val client = ipcClient(io) { this.address = address }
    val connected = checkNotNull(client.connect() as? IpcConnectResult.Connected) { "Not connected" }
    accepted.await() to connected.connection
}

class IpcListeningTest : FunSpec({
    val listening = listeningOf()

    test("refuses an address that is taken") {
        val taken = freshAddress()
        val first = bound(listening, taken)
        listening.bind(taken, IpcAccess.CURRENT_USER).shouldBeNull()
        first.close()
    }

    test("streams bytes until the peer closes and accepts nothing once closed") {
        val address = freshAddress()
        val listener = bound(listening, address)
        val (server, client) = dialed(listener, address)
        server.send(ByteString(1, 2))
        client.read().shouldBeInstanceOf<IpcReadResult.Received>().bytes shouldBe ByteString(1, 2)
        client.close()
        server.receive().shouldBeNull()
        server.close()
        shouldThrow<IllegalStateException> { server.send(ByteString(1)) }
        listener.close()
        listener.accept().shouldBeNull()
    }
})
