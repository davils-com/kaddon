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

import com.davils.kaddon.remote.channel.NotificationChannel
import com.davils.kaddon.remote.session.ServerSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.launch

internal class Follower<T>(private val scope: CoroutineScope, private val channel: NotificationChannel<T>) {
    private val sessions: Channel<ReceiveChannel<T>> = Channel(Channel.UNLIMITED)

    fun follow(session: ServerSession) {
        val values = Channel<T>(Channel.RENDEZVOUS)
        if (sessions.trySend(values).isFailure) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) { forwarded(session = session, values = values) }
    }

    fun end() {
        val _ = sessions.close()
    }

    suspend fun drain(collector: FlowCollector<T>) {
        for (values in sessions) collector.emitAll(values)
    }

    private suspend fun forwarded(session: ServerSession, values: SendChannel<T>) {
        try {
            session.notifications(channel).collect { value -> values.send(value) }
        } finally {
            val _ = values.close()
        }
    }
}
