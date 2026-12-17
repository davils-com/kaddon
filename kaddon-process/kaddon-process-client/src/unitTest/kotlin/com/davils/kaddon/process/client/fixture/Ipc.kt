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

package com.davils.kaddon.process.client.fixture

import com.davils.kaddon.process.client.internal.IpcConnector
import com.davils.konnect.ipc.core.address.IpcAddress
import com.davils.konnect.ipc.core.address.IpcName
import com.davils.konnect.ipc.server.IpcServer
import com.davils.konnect.ipc.server.ipcServer
import com.davils.kore.core.random.SecureEntropy
import com.davils.krypt.core.encoding.Hex
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.io.bytestring.ByteString

private const val NAME_BYTES: Int = 8

internal fun freeAddress(): IpcAddress {
    val suffix = Hex.encode(ByteString(SecureEntropy.nextBytes(NAME_BYTES)))
    val name = checkNotNull(IpcName.parseOrNull("kaddon-client-test-$suffix")) { "Not a name" }
    return IpcAddress.Named(name)
}

internal fun serverAt(address: IpcAddress, dispatcher: CoroutineDispatcher = Dispatchers.IO): IpcServer =
    ipcServer(dispatcher) { this.address = address }

internal fun connector(dispatcher: CoroutineDispatcher = Dispatchers.IO): IpcConnector = IpcConnector(dispatcher)
