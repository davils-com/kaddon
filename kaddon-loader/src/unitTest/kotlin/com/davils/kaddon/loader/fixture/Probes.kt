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

package com.davils.kaddon.loader.fixture

import com.davils.kaddon.core.addon.Addon
import java.util.concurrent.ConcurrentHashMap

object Probes {
    private val addons: MutableMap<String, () -> Addon<*, *, *>> = ConcurrentHashMap()

    @JvmStatic
    fun addonOf(id: String): Addon<*, *, *> {
        val factory = checkNotNull(addons[id]) { "No addon is registered" }
        return factory()
    }

    @JvmStatic
    fun fail(): Unit = error("secret")

    internal fun register(id: String, factory: () -> Addon<*, *, *>) {
        addons[id] = factory
    }
}
