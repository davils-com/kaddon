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

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.Unconfigured
import com.davils.kaddon.core.addon.UnconfiguredBuilder
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.extension.Extensions
import com.davils.kaddon.process.client.channel.ClientChannels
import com.davils.kaddon.process.client.channel.PublishedChannel
import com.davils.kaddon.process.client.channel.ServedChannel
import com.davils.kaddon.remote.session.ClientSession
import com.davils.kore.core.failure.attempted
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val BOARD: String = "com.davils.kaddon.process.client"

internal class Board {
    private val served: CompletableDeferred<Extensions<ServedChannel<*, *>>> = CompletableDeferred()
    private val published: CompletableDeferred<Extensions<PublishedChannel<*>>> = CompletableDeferred()

    val addon: Addon<UnconfiguredBuilder, Unconfigured, Board> = createAddon<Board>(BOARD) {
        val _ = served.complete(declare(ClientChannels.SERVED))
        val _ = published.complete(declare(ClientChannels.PUBLISHED))
        start { this@Board }
    }

    suspend fun serve(session: ClientSession) {
        val channels = served.await().values
        channels.value.forEach { extension -> extension.value.serveOn(session) }
    }

    suspend fun publish(session: ClientSession, scope: CoroutineScope) {
        val notifications = published.await().values
        notifications.value.forEach { extension ->
            val publication = extension.value
            scope.launch { val _ = attempted { publication.publishTo(session) } }
        }
    }
}
