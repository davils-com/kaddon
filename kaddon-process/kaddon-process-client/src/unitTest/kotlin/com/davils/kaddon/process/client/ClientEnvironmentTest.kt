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

package com.davils.kaddon.process.client

import com.davils.katalog.files.FilePath
import com.davils.konnect.ipc.core.address.IpcAddress
import com.davils.konnect.ipc.core.address.IpcName
import com.davils.konnect.ipc.core.address.IpcScope
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.ByteString

private val NAME: IpcName = checkNotNull(IpcName.parseOrNull("kaddon-client")) { "Not a name" }
private val isWindows: Boolean = System.getProperty("os.name").startsWith("Windows")
private val SOCKET: String = "C:\\kaddon\\client.sock".takeIf { _ -> isWindows } ?: "/run/user/1000/client.sock"

class ClientEnvironmentTest : FunSpec({
    context("the token") {
        test("goes into the environment as hexadecimal text and comes back") {
            val token = ByteString(ByteArray(size = Limits.TOKEN_BYTES) { index -> index.toByte() })
            val text = ClientEnvironment.tokenText(token)
            text.length shouldBe Limits.TOKEN_BYTES * 2
            ClientEnvironment.tokenOf(text) shouldBe token
        }

        test("is refused when it has another length or is no hexadecimal text") {
            ClientEnvironment.tokenOf("00").shouldBeNull()
            ClientEnvironment.tokenOf("z".repeat(Limits.TOKEN_BYTES * 2)).shouldBeNull()
        }
    }

    context("the address") {
        test("goes into the environment as text and comes back for every kind of address") {
            val socket = IpcAddress.UnixSocket(checkNotNull(FilePath.parseOrNull(SOCKET)) { "Not a path" })
            val addresses = listOf(
                IpcAddress.Named(NAME),
                IpcAddress.Named(name = NAME, scope = IpcScope.System),
                IpcAddress.WindowsPipe("kaddon-client"),
                socket,
            )
            addresses.map(ClientEnvironment::addressText) shouldBe listOf(
                "user:kaddon-client",
                "system:kaddon-client",
                "pipe:kaddon-client",
                "unix:${socket.path}",
            )
            addresses.map { address -> ClientEnvironment.addressOf(ClientEnvironment.addressText(address)) } shouldBe
                addresses
        }

        test("is refused when it is too long, has no known kind or is no address of its kind") {
            val refused = listOf(
                "user:" + "a".repeat(Limits.MAX_ADDRESS_LENGTH),
                "tcp:localhost",
                "user:Not A Name",
                "pipe:",
                "unix:relative/client.sock",
                "unix:",
                "unix:/run/\u0000/client.sock",
            )
            refused.map(ClientEnvironment::addressOf) shouldBe refused.map { _ -> null }
        }
    }
})
