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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.core.internal

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonLookup
import com.davils.kaddon.core.addon.AddonState
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import kotlin.reflect.KClass

internal class Lookup(private val topology: Topology) : AddonLookup {
    override val installed: List<AddonId>
        get() = topology.members.map { member -> member.id }.immutableList()

    override val running: List<AddonId>
        get() {
            val members = topology.members.filter { member -> member.state == AddonState.Running }
            return members.map { member -> member.id }.immutableList()
        }

    override fun isRunning(addon: Addon<*, *, *>): Boolean = topology.member(addon.id)?.state == AddonState.Running

    override fun <I : Any> find(addon: Addon<*, *, I>): I? = topology.member(addon.id)?.instanceOf(addon)

    override fun <T : Any> find(id: AddonId, type: KClass<T>): T? = topology.member(id)?.instanceAs(type)

    override fun toString(): String = "AddonLookup(installed=$installed)"
}
