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

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.message.Log
import com.davils.kore.core.failure.isolated
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.LoggerName
import com.davils.kore.kheck.record.LogEvent
import kotlinx.coroutines.channels.SendChannel

private const val ROOT: String = "client"

internal class ForwardingLogger(
    override val name: LoggerName,
    private val threshold: LogLevel,
    private val records: SendChannel<Log>,
) : Logger {
    override fun isEnabled(level: LogLevel): Boolean = level.isAtLeast(threshold)

    override fun emit(level: LogLevel, event: LogEvent) {
        if (!isEnabled(level)) return
        val record = isolated { recordOf(level, event) }.getOrNull() ?: return
        val _ = records.trySend(record)
    }

    override fun child(name: String): Logger {
        val named = isolated { this.name.child(name) }.getOrNull() ?: return this
        return ForwardingLogger(name = named, threshold = threshold, records = records)
    }

    override fun toString(): String = "ForwardingLogger(${name.value}, $threshold)"

    private fun recordOf(level: LogLevel, event: LogEvent): Log {
        val shown = event.fields.entries.take(Limits.MAX_LOG_FIELDS)
        val fields = shown.associate { (key, value) ->
            val name = bounded(key, Limits.MAX_LOG_FIELD_NAME_LENGTH)
            name to bounded(value.toString(), Limits.MAX_LOG_FIELD_VALUE_LENGTH)
        }
        return Log(
            level = level,
            logger = bounded(name.value.ifEmpty { ROOT }, Limits.MAX_LOGGER_LENGTH),
            message = bounded(event.message, Limits.MAX_LOG_MESSAGE_LENGTH),
            fields = fields,
        )
    }
}
