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

package com.davils.kaddon.process.client.internal

import com.davils.kaddon.process.client.ClientConfiguration
import com.davils.kore.core.failure.isolated

private const val AMBIGUOUS: Int = 2

internal fun configurationOf(found: () -> Iterable<ClientConfiguration>): ClientConfiguration? {
    val configurations = isolated { found().take(AMBIGUOUS) }.getOrNull()
    val single = configurations?.takeIf { taken -> taken.size < AMBIGUOUS } ?: return null
    return single.firstOrNull() ?: ClientConfiguration.Default
}
