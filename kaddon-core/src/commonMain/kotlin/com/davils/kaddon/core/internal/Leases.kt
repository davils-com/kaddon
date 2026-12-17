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

package com.davils.kaddon.core.internal

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet

private fun acquired(current: LeaseState): LeaseState {
    if (!current.isOpen) return current
    return current.copy(count = current.count + 1)
}

internal class Leases {
    private val state: MutableStateFlow<LeaseState> = MutableStateFlow(LeaseState(count = 0, isOpen = false))

    fun open() {
        state.update { current -> current.copy(isOpen = true) }
    }

    fun close(): Boolean {
        val previous = state.getAndUpdate { current -> current.copy(isOpen = false) }
        return previous.isOpen
    }

    suspend fun drained() {
        val _ = state.first { current -> current.count == 0 }
    }

    fun acquire(): Boolean = state.updateAndGet(::acquired).isOpen

    fun release() {
        state.update { current -> current.copy(count = current.count - 1) }
    }
}
