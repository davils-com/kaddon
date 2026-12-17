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

package com.davils.kaddon.process.fixture

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.process.agent.channel.AgentChannels
import com.davils.kaddon.process.agent.channel.PublishedChannel
import com.davils.kaddon.process.agent.channel.ServedChannel
import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.channel.NotificationChannel
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.channel.RemoteCodecs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

internal const val FIXTURES: String = "com.davils.kaddon.process.fixture"

internal const val ECHO_ID: String = "com.acme.echo"

internal val ECHO: RemoteChannel<String, String> =
    RemoteChannel(name = ChannelName("test.echo"), request = RemoteCodecs.text(), response = RemoteCodecs.text())

internal val SLOW: RemoteChannel<String, String> =
    RemoteChannel(name = ChannelName("test.slow"), request = RemoteCodecs.text(), response = RemoteCodecs.text())

internal val TICKS: NotificationChannel<String> = NotificationChannel(ChannelName("test.ticks"), RemoteCodecs.text())

object ChildAddons {
    @JvmStatic
    fun addonOf(id: String): Addon<*, *, *> = createAddon<String>(id = id) {
        extend(AgentChannels.SERVED, ServedChannel(ECHO) { request -> "echo $request" })
        extend(
            AgentChannels.SERVED,
            ServedChannel(SLOW) { request ->
                delay(1.minutes)
                request
            },
        )
        extend(AgentChannels.PUBLISHED, PublishedChannel(TICKS, ticks()))
        start { id }
    }

    private fun ticks(): Flow<String> = flow {
        while (true) {
            emit("tick")
            delay(50.milliseconds)
        }
    }
}
