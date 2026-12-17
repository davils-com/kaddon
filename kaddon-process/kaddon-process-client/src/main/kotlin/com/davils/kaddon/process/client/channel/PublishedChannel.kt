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

package com.davils.kaddon.process.client.channel

import com.davils.kaddon.remote.channel.NotificationChannel
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kaddon.remote.session.ClientSession
import com.davils.kore.core.outcome.failureOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.takeWhile

/**
 * Notifications an addon in a client publishes: the client collects [values] once and sends every value to the server
 * on [channel]. An extension of [ClientChannels.PUBLISHED].
 *
 * The flow is collected in the scope of the session from the moment the addon started until the session ends; a
 * failure of the flow ends the publication and nothing else. A value larger than
 * [com.davils.kaddon.remote.Limits.MAX_PAYLOAD_BYTES] is dropped.
 *
 * Immutable and thread-safe if [values] is.
 *
 * @param T the values.
 * @property channel the channel.
 * @property values the values.
 * @since 1.0.0
 */
public class PublishedChannel<T>(public val channel: NotificationChannel<T>, public val values: Flow<T>) {
    internal suspend fun publishTo(session: ClientSession) {
        val published = values.takeWhile { value ->
            session.notify(channel = channel, value = value).failureOrNull() !is CallFailure.Closed
        }
        published.collect()
    }

    /**
     * Shows the name of the channel.
     *
     * @return the published channel as text.
     * @since 1.0.0
     */
    override fun toString(): String = "PublishedChannel(${channel.name})"
}
