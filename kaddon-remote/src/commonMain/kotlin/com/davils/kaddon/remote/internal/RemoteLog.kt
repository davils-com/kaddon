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

import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.Role
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kore.core.failure.isolated
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.log
import com.davils.kore.kheck.record.LogEventBuilder

private const val LOGGER: String = "kaddon.remote"
private const val ROLE: String = "role"
private const val FAILURE: String = "failure"

internal class RemoteLog(root: Logger, role: Role) {
    private val logger: Logger = isolated { root.child(LOGGER) }.getOrDefault(Logger.None)
    private val role: String = role.name

    fun opened() {
        write(LogLevel.Info) {
            field(name = ROLE, value = role)
            "A session was opened"
        }
    }

    fun refused(failure: ProtocolFailure) {
        write(LogLevel.Warn) {
            field(name = ROLE, value = role)
            field(name = FAILURE, value = failure.toString())
            "A handshake was refused"
        }
    }

    fun violated(failure: ProtocolFailure, isClosing: Boolean) {
        write(LogLevel.Warn) {
            field(name = ROLE, value = role)
            field(name = FAILURE, value = failure.toString())
            field(name = "closing", value = isClosing)
            "The other side broke the protocol"
        }
    }

    fun closed(reason: ByeReason, isRemote: Boolean) {
        write(LogLevel.Info) {
            field(name = ROLE, value = role)
            field(name = "reason", value = reason.name)
            field(name = "remote", value = isRemote)
            "A session was closed"
        }
    }

    private inline fun write(level: LogLevel, crossinline event: LogEventBuilder.() -> String) {
        val isEnabled = isolated { logger.isEnabled(level) }.getOrDefault(false)
        if (!isEnabled) return
        val _ = isolated { logger.log(level) { event() } }
    }
}
