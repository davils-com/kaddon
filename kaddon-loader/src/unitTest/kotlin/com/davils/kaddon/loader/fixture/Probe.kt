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

import com.davils.kaddon.core.pipeline.Pipeline
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

internal const val NO_LOADER: String = "none"

internal class Probe {
    private val loaders: MutableMap<String, String> = ConcurrentHashMap()
    val pipeline: AtomicReference<Pipeline<String, String>?> = AtomicReference(null)

    fun record(phase: String) {
        val loader = Thread.currentThread().contextClassLoader
        loaders[phase] = loader?.name ?: NO_LOADER
    }

    fun loaderIn(phase: String): String? = loaders[phase]
}
