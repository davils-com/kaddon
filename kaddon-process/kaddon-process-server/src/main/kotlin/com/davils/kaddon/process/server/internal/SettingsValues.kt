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

package com.davils.kaddon.process.server.internal

import com.davils.kaddon.core.addon.Settings
import com.davils.kaddon.remote.Limits
import com.davils.kore.core.failure.isolated
import com.davils.kaddon.remote.message.Settings as SettingsMessage

internal fun valuesOf(settings: Settings): Map<String, String>? {
    val keys = settings.keys
    val shown = keys.take(Limits.MAX_SETTINGS)
    val values = shown.mapNotNull { key -> settings.value(key)?.let { value -> key to value } }.toMap()
    val isComplete = keys.size <= Limits.MAX_SETTINGS && values.size == keys.size
    val message = isolated { SettingsMessage(values) }.getOrNull()
    return message.takeIf { _ -> isComplete }?.values
}
