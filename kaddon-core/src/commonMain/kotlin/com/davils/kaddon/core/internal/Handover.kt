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

import com.davils.kaddon.core.addon.AddonContext
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.extension.Extension
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

internal class Handover<T : Any, I : Any>(
    private val point: DeclaredPoint<T>,
    private val drain: suspend AddonContext.(I, List<Extension<T>>) -> Unit,
    private val resume: suspend AddonContext.(I, List<Extension<T>>) -> Unit,
) {
    fun departure(
        owner: Member<*, I>,
        context: AddonContext,
        instance: I,
        isLeaving: (AddonId) -> Boolean,
    ): Departure? {
        val present = point.view.values.value
        val leaving = present.filter { extension -> isLeaving(extension.addon) }
        if (leaving.isEmpty()) return null
        val extensions = leaving.immutableList()
        return Departure(
            owner = owner,
            point = point.name,
            drain = { context.drain(instance, extensions) },
            resume = { context.resume(instance, extensions) },
        )
    }
}
