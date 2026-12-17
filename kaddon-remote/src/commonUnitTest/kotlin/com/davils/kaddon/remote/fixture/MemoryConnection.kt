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

package com.davils.kaddon.remote.fixture

import com.davils.kaddon.remote.session.Connection
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.io.bytestring.ByteString

internal class MemoryConnection(
    private val inbox: Channel<ByteString>,
    private val outbox: Channel<ByteString>,
) : Connection {
    private val closed: MutableStateFlow<Boolean> = MutableStateFlow(false)

    val isClosed: Boolean get() = closed.value

    override suspend fun send(bytes: ByteString) {
        outbox.send(bytes)
    }

    override suspend fun receive(): ByteString? = inbox.receiveCatching().getOrNull()

    override fun close() {
        closed.value = true
        outbox.close()
        inbox.close()
    }
}

internal fun connectionPair(): Pair<MemoryConnection, MemoryConnection> {
    val forth = Channel<ByteString>(Channel.UNLIMITED)
    val back = Channel<ByteString>(Channel.UNLIMITED)
    return MemoryConnection(inbox = back, outbox = forth) to MemoryConnection(inbox = forth, outbox = back)
}
