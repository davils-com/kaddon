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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonLookup
import com.davils.kaddon.core.addon.Dependency
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

internal class Slot<D : Any>(private val id: AddonId, private val resolve: (AddonLookup) -> D?) : Dependency<D> {
    private val filled: AtomicReference<Filled<D>?> = AtomicReference(null)

    fun bind(lookup: AddonLookup) {
        val instance = checkNotNull(resolve(lookup)) { MISSING }
        filled.store(Filled(instance))
    }

    fun clear() {
        filled.store(null)
    }

    override fun get(): D {
        val current = checkNotNull(filled.load()) { UNBOUND }
        return current.instance
    }

    override fun toString(): String = "Dependency($id)"

    private data class Filled<D>(val instance: D)

    private companion object {
        private const val MISSING: String = "A required addon does not run or its instance is of another class"
        private const val UNBOUND: String = "A dependency is reachable only once the addon that needs it starts"
    }
}
