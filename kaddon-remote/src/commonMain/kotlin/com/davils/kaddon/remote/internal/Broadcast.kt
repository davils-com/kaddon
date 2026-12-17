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

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ChannelResult
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet

internal class Broadcast<T>(capacity: Int, overflow: BufferOverflow) {
    private val audience: MutableStateFlow<Audience<T>> = MutableStateFlow(Audience(emptyList(), isEnded = false))

    val flow: Flow<T> = flow {
        val listener = Channel<T>(capacity = capacity, onBufferOverflow = overflow)
        joined(listener)
        try {
            emitAll(listener)
        } finally {
            audience.update { current -> current.without(listener) }
        }
    }

    fun offer(value: T): Offer {
        val listeners = audience.value.listeners
        if (listeners.isEmpty()) return Offer.Unrouted
        val refused = listeners.count { listener -> isFull(listener.trySend(value)) }
        return Offer.Full.takeIf { refused > 0 } ?: Offer.Delivered
    }

    fun end() {
        val previous = audience.getAndUpdate { _ -> Audience(emptyList(), isEnded = true) }
        previous.listeners.forEach { listener -> listener.close() }
    }

    private fun joined(listener: SendChannel<T>) {
        val now = audience.updateAndGet { current -> current.with(listener) }
        if (now.isEnded) listener.close()
    }

    private class Audience<T>(val listeners: List<SendChannel<T>>, val isEnded: Boolean) {
        fun with(listener: SendChannel<T>): Audience<T> = takeIf { isEnded } ?: Audience(listeners + listener, isEnded)

        fun without(listener: SendChannel<T>): Audience<T> = Audience(listeners - listener, isEnded)
    }

    private companion object {
        private fun isFull(result: ChannelResult<Unit>): Boolean = result.isFailure && !result.isClosed
    }
}
