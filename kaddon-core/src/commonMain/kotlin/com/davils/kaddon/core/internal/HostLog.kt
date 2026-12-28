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

package com.davils.kaddon.core.internal

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.failure.isolated
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.log
import com.davils.kore.kheck.record.LogEventBuilder
import kotlin.reflect.KClass
import kotlin.time.Duration

private const val HOST_LOGGER: String = "kaddon.host"
private const val ADDON_LOGGER: String = "kaddon.addon"
private const val HOST: String = "host"
private const val ADDON: String = "addon"
private const val POINT: String = "point"
private const val CAUSE: String = "cause"
private const val FAILURE: String = "failure"

internal class HostLog(private val root: Logger, private val identity: HostIdentity) {
    private val logger: Logger = isolated { root.child(HOST_LOGGER) }.getOrDefault(Logger.None)

    fun addonLogger(id: AddonId): Logger {
        val named = isolated { root.child(ADDON_LOGGER).child(id.value) }
        return named.getOrDefault(Logger.None)
    }

    fun started(addons: Int, elapsed: Duration) {
        write(LogLevel.Info) {
            named()
            field(name = "addons", value = addons)
            duration(name = "elapsed", value = elapsed)
            "The host started"
        }
    }

    fun startFailed(failure: Any) {
        write(LogLevel.Error) {
            named()
            field(name = FAILURE, value = failure.toString())
            "The host failed to start"
        }
    }

    fun concluded(id: AddonId, reason: String) {
        write(LogLevel.Info) {
            addon(id)
            field(name = "reason", value = reason)
            "An addon concluded the start of the host"
        }
    }

    fun stopping() {
        write(LogLevel.Info) {
            named()
            "The host is stopping"
        }
    }

    fun stopped() {
        write(LogLevel.Info) {
            named()
            "The host stopped"
        }
    }

    fun addonStarted(id: AddonId) {
        write(LogLevel.Debug) {
            addon(id)
            "An addon started"
        }
    }

    fun addonFailed(id: AddonId, cause: KClass<out Throwable>) {
        write(LogLevel.Error) {
            addon(id)
            field(name = CAUSE, value = nameOf(cause))
            "A coroutine of an addon failed"
        }
    }

    fun addonRecovered(id: AddonId) {
        write(LogLevel.Info) {
            addon(id)
            "An addon recovered"
        }
    }

    fun interceptorFailed(pipeline: String, id: AddonId, cause: KClass<out Throwable>) {
        write(LogLevel.Warn) {
            addon(id)
            field(name = "pipeline", value = pipeline)
            field(name = CAUSE, value = nameOf(cause))
            "An interceptor failed"
        }
    }

    fun serviceDenied(id: AddonId, service: String, capability: String) {
        write(LogLevel.Warn) {
            addon(id)
            field(name = "service", value = service)
            field(name = "capability", value = capability)
            "A service was denied to an addon"
        }
    }

    fun addonLoaded(id: AddonId) {
        write(LogLevel.Info) {
            addon(id)
            "An addon was loaded"
        }
    }

    fun loadFailed(id: AddonId, failure: Any) {
        write(LogLevel.Warn) {
            addon(id)
            field(name = FAILURE, value = failure.toString())
            "An addon could not be loaded"
        }
    }

    fun addonUnloaded(id: AddonId) {
        write(LogLevel.Info) {
            addon(id)
            "An addon was unloaded"
        }
    }

    fun unloadFailed(id: AddonId, failure: Any) {
        write(LogLevel.Warn) {
            addon(id)
            field(name = FAILURE, value = failure.toString())
            "An addon could not be unloaded"
        }
    }

    fun addonStopped(id: AddonId, isClean: Boolean, retained: Int) {
        val level = LogLevel.Warn.takeUnless { isClean } ?: LogLevel.Debug
        write(level) {
            addon(id)
            field(name = "clean", value = isClean)
            field(name = "retained", value = retained)
            "An addon stopped"
        }
    }

    fun drainFailed(id: AddonId, point: String, cause: KClass<out Throwable>?) {
        write(LogLevel.Warn) {
            addon(id)
            field(name = POINT, value = point)
            field(name = CAUSE, value = shownCause(cause))
            "An addon did not drain the extensions that leave its point"
        }
    }

    fun resumeFailed(id: AddonId, point: String, cause: KClass<out Throwable>?) {
        write(LogLevel.Warn) {
            addon(id)
            field(name = POINT, value = point)
            field(name = CAUSE, value = shownCause(cause))
            "An addon did not resume the extensions that stay on its point"
        }
    }

    fun releaseFailed(id: AddonId, cause: KClass<out Throwable>?) {
        write(LogLevel.Warn) {
            addon(id)
            field(name = CAUSE, value = shownCause(cause))
            "The origin of an addon could not be released"
        }
    }

    private fun shownCause(cause: KClass<out Throwable>?): String {
        val found = cause ?: return TIMED_OUT
        return nameOf(found)
    }

    private inline fun write(level: LogLevel, crossinline event: LogEventBuilder.() -> String) {
        val isEnabled = isolated { logger.isEnabled(level) }.getOrDefault(false)
        if (!isEnabled) return
        val _ = isolated { logger.log(level) { event() } }
    }

    private fun LogEventBuilder.named() {
        field(name = HOST, value = identity.name)
    }

    private fun LogEventBuilder.addon(id: AddonId) {
        named()
        field(name = ADDON, value = id.value)
    }

    private companion object {
        private const val TIMED_OUT: String = "timeout"
    }
}
