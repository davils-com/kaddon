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
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.io.bytestring.ByteString

internal class Notifications(private val buffer: Int) {
    private val broadcasts: MutableStateFlow<Map<ChannelName, Broadcast<ByteString>>> = MutableStateFlow(emptyMap())
    private val ended: MutableStateFlow<Boolean> = MutableStateFlow(false)

    fun flowOf(name: ChannelName): Flow<ByteString> {
        val created = Broadcast<ByteString>(capacity = buffer, overflow = BufferOverflow.SUSPEND)
        val all = broadcasts.updateAndGet { current -> current + (name to (current[name] ?: created)) }
        val broadcast = all.getValue(name)
        if (ended.value) broadcast.end()
        return broadcast.flow
    }

    fun offer(name: ChannelName, payload: ByteString): Offer = broadcasts.value[name]?.offer(payload) ?: Offer.Unrouted

    fun end() {
        ended.value = true
        broadcasts.value.values.forEach { broadcast -> broadcast.end() }
    }
}
