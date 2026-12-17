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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.process.server.RemoteAddon
import com.davils.kaddon.process.server.RemoteState
import com.davils.kaddon.remote.channel.NotificationChannel
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kore.core.outcome.Outcome
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow

internal class Proxy(private val supervisor: Supervisor) : RemoteAddon {
    override val id: AddonId get() = supervisor.id

    override val state: StateFlow<RemoteState> get() = supervisor.state

    override suspend fun <Req, Res> call(channel: RemoteChannel<Req, Res>, request: Req): Outcome<Res, CallFailure> {
        if (supervisor.state.value != RemoteState.Running) return Outcome.Failure(CallFailure.NotOpen)
        val life = supervisor.current.value
        return life.session.call(channel = channel, request = request)
    }

    override fun <T> notifications(channel: NotificationChannel<T>): Flow<T> =
        flow { followed(channel = channel, collector = this) }

    override fun toString(): String = "RemoteAddon($id, ${state.value})"

    private suspend fun <T> followed(channel: NotificationChannel<T>, collector: FlowCollector<T>) {
        val relay = supervisor.relay
        coroutineScope {
            val follower = Follower(scope = this, channel = channel)
            relay.join(follower)
            try {
                follower.drain(collector)
            } finally {
                relay.leave(follower)
            }
        }
    }
}
