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

package com.davils.kaddon.testing

import com.davils.kaddon.core.addon.Settings

/**
 * Settings held in a map, for tests of addons that read settings, such as
 * `testHost(scope) { settings { MapSettings(mapOf("currency" to "EUR")) } }`.
 *
 * @constructor Creates settings of [values].
 * @param values the values by key.
 * @since 1.0.0
 */
public class MapSettings(private val values: Map<String, String>) : Settings {
    /**
     * The keys of [values].
     *
     * @since 1.0.0
     */
    override val keys: Set<String> get() = values.keys

    /**
     * Returns the value of [key].
     *
     * @param key the key.
     * @return the value, or `null` if there is none.
     * @since 1.0.0
     */
    override fun value(key: String): String? = values[key]

    /**
     * Shows the number of values, never a value.
     *
     * @return the settings as text.
     * @since 1.0.0
     */
    override fun toString(): String = "MapSettings(keys=${values.size})"
}
