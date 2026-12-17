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

import com.davils.kaddon.loader.LoaderEvent
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private const val ATTEMPTS: Int = 200

internal suspend inline fun <reified T : LoaderEvent> Bench.awaitEvent(): T {
    repeat(ATTEMPTS) {
        val found = events.payloads.filterIsInstance<T>()
        if (found.isNotEmpty()) return found.first()
        collect()
    }
    error("No event arrived")
}

internal suspend fun collect() {
    System.gc()
    delay(25.milliseconds)
}
