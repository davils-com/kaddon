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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.extension.Extension
import com.davils.kaddon.core.extension.ExtensionPoint
import com.davils.kaddon.core.extension.Extensions
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class DeclaredPoint<T : Any>(val point: ExtensionPoint<T>) {
    private val current: MutableStateFlow<List<Extension<T>>> = MutableStateFlow(emptyList())

    val view: Extensions<T> = Extensions(point = point.name, values = current.asStateFlow())

    val name: String get() = point.name

    val size: Int get() = current.value.size

    fun publish(contributions: List<Contribution<*>>): List<ExtensionChange> {
        val before = contributors()
        val extensions = contributions.mapNotNull { contribution -> contribution.extensionAs(point.type) }
        current.value = extensions.immutableList()
        val after = contributors()
        val added = after.filter { addon -> addon !in before }
        val removed = before.filter { addon -> addon !in after }
        val changes = added.map { addon -> ExtensionChange(point = name, addon = addon, isAdded = true) }
        return changes + removed.map { addon -> ExtensionChange(point = name, addon = addon, isAdded = false) }
    }

    private fun contributors(): Set<AddonId> = current.value.mapTo(linkedSetOf()) { extension -> extension.addon }
}
