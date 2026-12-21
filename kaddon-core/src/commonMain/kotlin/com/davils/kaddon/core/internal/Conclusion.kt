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

@file:OptIn(ExperimentalAtomicApi::class)

package com.davils.kaddon.core.internal

import com.davils.kore.core.validation.validateOrThrow
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

internal class Conclusion(isAllowed: Boolean) {
    private val state: AtomicReference<ConclusionState> =
        AtomicReference(ConclusionState.Open.takeIf { isAllowed } ?: ConclusionState.Closed)

    val reason: String? get() = (state.load() as? ConclusionState.Concluded)?.reason

    fun conclude(reason: String) {
        val isValid = DOTTED_NAME.matches(reason)
        val next = ConclusionState.Concluded(reason).takeIf { isValid } ?: ConclusionState.Open
        val previous = state.compareAndExchange(expectedValue = ConclusionState.Open, newValue = next)
        val _ = ConclusionRequest(reason = reason, previous = previous).validateOrThrow(ConclusionRequest.SUBJECT)
    }

    fun close() {
        val _ = state.compareAndSet(expectedValue = ConclusionState.Open, newValue = ConclusionState.Closed)
    }
}
