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

package com.davils.kaddon.loader.internal

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.failure.isolated
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.log
import com.davils.kore.kheck.record.LogEventBuilder

private const val LOGGER: String = "kaddon.loader"
private const val ADDON: String = "addon"
private const val DIGEST: String = "digest"

internal class LoaderLog(root: Logger) {
    private val logger: Logger = isolated { root.child(LOGGER) }.getOrDefault(Logger.None)

    fun loaded(addon: AddonId, digest: ArchiveDigest) {
        write(LogLevel.Info) {
            field(name = ADDON, value = addon.value)
            field(name = DIGEST, value = digest.hex)
            "An archive was loaded into a class space"
        }
    }

    fun refused(digest: ArchiveDigest, failure: Any) {
        write(LogLevel.Warn) {
            field(name = DIGEST, value = digest.hex)
            field(name = "failure", value = failure.toString())
            "An archive was not loaded"
        }
    }

    fun denied(addon: AddonId, className: String, denials: Long) {
        write(LogLevel.Warn) {
            field(name = ADDON, value = addon.value)
            field(name = "class", value = className)
            field(name = "denials", value = denials)
            "A class space denied a class"
        }
    }

    fun collected(addon: AddonId, digest: ArchiveDigest) {
        write(LogLevel.Debug) {
            field(name = ADDON, value = addon.value)
            field(name = DIGEST, value = digest.hex)
            "A released class space was collected"
        }
    }

    fun retained(addon: AddonId, digest: ArchiveDigest) {
        write(LogLevel.Error) {
            field(name = ADDON, value = addon.value)
            field(name = DIGEST, value = digest.hex)
            "A released class space is still reachable"
        }
    }

    private inline fun write(level: LogLevel, crossinline event: LogEventBuilder.() -> String) {
        val isEnabled = isolated { logger.isEnabled(level) }.getOrDefault(false)
        if (!isEnabled) return
        val _ = isolated { logger.log(level) { event() } }
    }
}
