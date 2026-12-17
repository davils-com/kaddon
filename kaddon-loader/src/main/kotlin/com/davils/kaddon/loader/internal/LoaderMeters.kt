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

package com.davils.kaddon.loader.internal

import com.davils.kaddon.core.addon.AddonId
import com.davils.kollect.core.Family
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.meter.Counter
import com.davils.kore.core.failure.isolated

private const val HOST: String = "host"
private const val ADDON: String = "addon"

internal class LoaderMeters(registry: MeterRegistry, private val host: String) {
    private val denials: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.loader.denials",
        text = "The classes class spaces denied to their addons.",
    )
    private val retained: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.loader.retained",
        text = "The released class spaces still reachable after the release timeout.",
    )

    fun denied(addon: AddonId) {
        val _ = isolated { denials.with(host, addon.value).increment() }
    }

    fun retained(addon: AddonId) {
        val _ = isolated { retained.with(host, addon.value).increment() }
    }

    private companion object {
        private fun counterOf(registry: MeterRegistry, metric: String, text: String): Family<Counter> {
            val registration = registry.counter(metric) {
                description = text
                labelKeys(HOST, ADDON)
            }
            return registration.family
        }
    }
}
