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

package com.davils.kaddon.remote.internal

import com.davils.kaddon.remote.Limits

internal data class MapBounds(val entries: Int, val keyLength: Int, val valueLength: Int) {
    companion object {
        val SETTINGS: MapBounds = MapBounds(
            entries = Limits.MAX_SETTINGS,
            keyLength = Limits.MAX_SETTING_KEY_LENGTH,
            valueLength = Limits.MAX_SETTING_VALUE_LENGTH,
        )

        val LOG_FIELDS: MapBounds = MapBounds(
            entries = Limits.MAX_LOG_FIELDS,
            keyLength = Limits.MAX_LOG_FIELD_NAME_LENGTH,
            valueLength = Limits.MAX_LOG_FIELD_VALUE_LENGTH,
        )
    }
}
