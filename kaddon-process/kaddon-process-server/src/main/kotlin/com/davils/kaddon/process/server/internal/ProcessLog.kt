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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.process.server.internal

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.process.server.ProcessFailure
import com.davils.kaddon.remote.message.Log
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.text.SafeText
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.log
import com.davils.kore.kheck.record.LogEventBuilder

private const val LOGGER: String = "kaddon.process.server"
private const val ADDON: String = "addon"
private const val FAILURE: String = "failure"
private const val SHOWN_LENGTH: Int = 256

internal class ProcessLog(root: Logger) {
    private val logger: Logger = isolated { root.child(LOGGER) }.getOrDefault(Logger.None)

    fun started(addon: AddonId, restarts: Int) {
        write(LogLevel.Info) {
            field(name = ADDON, value = addon.value)
            field(name = "restarts", value = restarts.toLong())
            "The process of an addon started"
        }
    }

    fun lost(addon: AddonId, failure: ProcessFailure) {
        write(LogLevel.Warn) {
            field(name = ADDON, value = addon.value)
            field(name = FAILURE, value = failure.toString())
            "The process of an addon was lost"
        }
    }

    fun gaveUp(addon: AddonId, failure: ProcessFailure) {
        write(LogLevel.Error) {
            field(name = ADDON, value = addon.value)
            field(name = FAILURE, value = failure.toString())
            "The process of an addon was given up"
        }
    }

    fun wrote(addon: AddonId, output: Long, error: Long) {
        if (output + error == 0L) return
        write(LogLevel.Info) {
            field(name = ADDON, value = addon.value)
            field(name = "output", value = output)
            field(name = "error", value = error)
            "The process of an addon wrote to its standard streams"
        }
    }

    fun forwarded(addon: AddonId, record: Log) {
        write(record.level) {
            field(name = ADDON, value = addon.value)
            field(name = "logger", value = SafeText.text(record.logger, SHOWN_LENGTH))
            field(name = "message", value = SafeText.text(record.message, SHOWN_LENGTH))
            field(name = "fields", value = record.fields.size.toLong())
            "The process of an addon logged a record"
        }
    }

    private inline fun write(level: LogLevel, crossinline event: LogEventBuilder.() -> String) {
        val isEnabled = isolated { logger.isEnabled(level) }.getOrDefault(false)
        if (!isEnabled) return
        val _ = isolated { logger.log(level) { event() } }
    }
}
