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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.extension.Extension
import com.davils.kaddon.core.extension.ExtensionPoint
import kotlin.reflect.KClass
import kotlin.reflect.safeCast

internal class Contribution<T : Any>(
    val point: ExtensionPoint<T>,
    val addon: AddonId,
    private val value: T,
    private val order: Int,
    val key: String?,
    private val sequence: Int,
) {
    val name: String get() = point.name

    fun isOf(other: ExtensionPoint<*>): Boolean = point.type == other.type

    fun <R : Any> extensionAs(type: KClass<R>): Extension<R>? =
        type.safeCast(value)?.let { found -> Extension(addon = addon, value = found, order = order, key = key) }

    companion object {
        fun ordering(position: (Contribution<*>) -> Int): Comparator<Contribution<*>> =
            compareBy<Contribution<*>>({ found -> found.order }, position, { found -> found.sequence })
    }
}
