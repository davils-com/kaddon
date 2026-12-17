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

import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.remote.message.MessageType
import com.davils.kore.kheck.LogLevel

internal const val TYPE_KEY: Long = 0L

private const val PROTOCOL: String = "protocol"
private const val ID: String = "id"
private const val CHANNEL: String = "channel"
private const val PAYLOAD: String = "payload"

internal val SCHEMAS: Map<MessageType, List<String>> = mapOf(
    MessageType.Hello to listOf(PROTOCOL, "token"),
    MessageType.Ready to listOf(PROTOCOL, "version"),
    MessageType.Load to listOf("part", "total", "digest", "bytes"),
    MessageType.Settings to listOf("values"),
    MessageType.Start to emptyList(),
    MessageType.Started to emptyList(),
    MessageType.Stop to emptyList(),
    MessageType.Stopped to emptyList(),
    MessageType.Health to listOf(ID),
    MessageType.HealthReply to listOf(ID, "status"),
    MessageType.Call to listOf(ID, CHANNEL, PAYLOAD),
    MessageType.Reply to listOf(ID, PAYLOAD),
    MessageType.Fault to listOf(ID, "code"),
    MessageType.Notify to listOf(CHANNEL, PAYLOAD),
    MessageType.Log to listOf("level", "logger", "message", "fields"),
    MessageType.Bye to listOf("reason"),
)

internal val HEALTH_IDS: Map<HealthStatus, Int> = mapOf(
    HealthStatus.Up to 1,
    HealthStatus.Degraded to 2,
    HealthStatus.Down to 3,
)

internal val LEVEL_IDS: Map<LogLevel, Int> = mapOf(
    LogLevel.Trace to 1,
    LogLevel.Debug to 2,
    LogLevel.Info to 3,
    LogLevel.Warn to 4,
    LogLevel.Error to 5,
)

internal fun fieldsOf(type: MessageType): List<String> = SCHEMAS.getValue(type)
