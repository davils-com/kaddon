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

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonLookup
import com.davils.kaddon.core.addon.Dependency
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

internal class LiveSlot<D : Any>(private val addon: Addon<*, *, D>) : Dependency<D?> {
    private val bound: AtomicReference<AddonLookup?> = AtomicReference(null)

    fun bind(lookup: AddonLookup) {
        bound.store(lookup)
    }

    fun clear() {
        bound.store(null)
    }

    override fun get(): D? {
        val lookup = checkNotNull(bound.load()) { UNBOUND }
        return lookup.find(addon)
    }

    override fun toString(): String = "Dependency(${addon.id}?)"

    private companion object {
        private const val UNBOUND: String = "A dependency is reachable only once the addon that needs it starts"
    }
}
