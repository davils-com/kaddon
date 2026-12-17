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

package com.davils.kaddon.remote.internal

import com.davils.kaddon.remote.channel.ChannelName
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.io.bytestring.ByteString

internal class Notifications(private val buffer: Int) {
    private val flows: MutableStateFlow<Map<ChannelName, MutableSharedFlow<ByteString>>> = MutableStateFlow(emptyMap())

    fun flowOf(name: ChannelName): SharedFlow<ByteString> {
        val created = MutableSharedFlow<ByteString>(extraBufferCapacity = buffer)
        val all = flows.updateAndGet { current -> current + (name to (current[name] ?: created)) }
        return all.getValue(name)
    }

    fun offer(name: ChannelName, payload: ByteString): Offer {
        val flow = flows.value[name]?.takeIf { candidate -> candidate.subscriptionCount.value > 0 }
            ?: return Offer.Unrouted
        return Offer.Delivered.takeIf { flow.tryEmit(payload) } ?: Offer.Full
    }
}
