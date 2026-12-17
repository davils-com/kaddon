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

import com.davils.kaddon.core.addon.AddonHandle
import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class Topology(initial: List<Member<*, *>>) {
    private val current: MutableStateFlow<List<Member<*, *>>> = MutableStateFlow(initial.immutableList())
    private val handleFlow: MutableStateFlow<List<AddonHandle>> = MutableStateFlow(handlesOf(initial))

    val members: List<Member<*, *>> get() = current.value

    val handles: StateFlow<List<AddonHandle>> = handleFlow.asStateFlow()

    fun add(member: Member<*, *>) {
        publish(current.value + member)
    }

    fun remove(members: List<Member<*, *>>) {
        publish(current.value.filter { member -> member !in members })
    }

    fun member(id: AddonId): Member<*, *>? = current.value.firstOrNull { member -> member.id == id }

    private fun publish(next: List<Member<*, *>>) {
        current.value = next.immutableList()
        handleFlow.value = handlesOf(next)
    }

    private companion object {
        fun handlesOf(members: List<Member<*, *>>): List<AddonHandle> =
            members.map { member -> member.handle }.immutableList()
    }
}
