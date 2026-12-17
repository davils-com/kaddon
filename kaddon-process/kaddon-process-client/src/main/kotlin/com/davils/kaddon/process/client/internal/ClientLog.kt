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

import com.davils.kore.core.failure.isolated
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.log
import com.davils.kore.kheck.record.LogEventBuilder

private const val LOGGER: String = "kaddon.process.client"

internal class ClientLog(root: Logger) {
    private val logger: Logger = isolated { root.child(LOGGER) }.getOrDefault(Logger.None)

    fun notStarted(failure: Any) {
        write(LogLevel.Error) {
            field(name = "failure", value = failure.toString())
            "The client did not start its addon"
        }
    }

    private inline fun write(level: LogLevel, crossinline event: LogEventBuilder.() -> String) {
        val isEnabled = isolated { logger.isEnabled(level) }.getOrDefault(false)
        if (!isEnabled) return
        val _ = isolated { logger.log(level) { event() } }
    }
}
