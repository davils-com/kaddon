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

package com.davils.kaddon.process.client.internal

import com.davils.kaddon.process.client.fixture.connector
import com.davils.kaddon.process.client.fixture.freeAddress
import com.davils.kaddon.process.client.fixture.serverAt
import com.davils.konnect.ipc.core.connection.IpcReadResult
import com.davils.konnect.ipc.server.outcome.IpcAcceptResult
import com.davils.konnect.ipc.server.outcome.IpcBindResult
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.io.bytestring.ByteString

private val REQUEST: ByteString = ByteString(1, 2, 3)
private val RESPONSE: ByteString = ByteString(4)

class IpcConnectorTest : FunSpec({
    test("connects to the address of its server and moves bytes both ways until the server is gone") {
        val address = freeAddress()
        val server = serverAt(address)
        try {
            server.bind() shouldBe IpcBindResult.Bound
            val accepted = async { server.accept() }
            val connection = checkNotNull(connector().connect(address)) { "Not connected" }
            val peer = accepted.await().shouldBeInstanceOf<IpcAcceptResult.Accepted>().connection
            connection.send(REQUEST)
            peer.read().shouldBeInstanceOf<IpcReadResult.Received>().bytes shouldBe REQUEST
            peer.write(RESPONSE)
            connection.receive() shouldBe RESPONSE
            connection.toString() shouldBe "IpcStream(open=true)"
            peer.close()
            connection.receive().shouldBeNull()
            shouldThrow<IllegalStateException> { connection.send(REQUEST) }
            connection.close()
        } finally {
            server.close()
        }
    }

    test("finds no server at an address nobody listens on") {
        val found = connector().connect(freeAddress())
        found.shouldBeNull()
    }
})
