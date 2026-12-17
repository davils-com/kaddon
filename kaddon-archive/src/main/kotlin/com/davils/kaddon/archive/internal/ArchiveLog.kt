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

package com.davils.kaddon.archive.internal

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kore.core.failure.isolated
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.log
import com.davils.kore.kheck.record.LogEventBuilder

private const val LOGGER: String = "kaddon.archive"
private const val DIGEST: String = "digest"
private const val FAILURE: String = "failure"
private const val UNREAD: String = "none"

internal class ArchiveLog(root: Logger) {
    private val logger: Logger = isolated { root.child(LOGGER) }.getOrDefault(Logger.None)

    fun read(digest: ArchiveDigest, entries: Int) {
        write(LogLevel.Debug) {
            field(name = DIGEST, value = digest.hex)
            field(name = "entries", value = entries)
            "An archive was read"
        }
    }

    fun refused(digest: ArchiveDigest?, failure: Any) {
        write(LogLevel.Warn) {
            field(name = DIGEST, value = digest?.hex ?: UNREAD)
            field(name = FAILURE, value = failure.toString())
            "An archive was refused"
        }
    }

    fun verified(digest: ArchiveDigest, verifier: String, signers: Int) {
        write(LogLevel.Info) {
            field(name = DIGEST, value = digest.hex)
            field(name = "verifier", value = verifier)
            field(name = "signers", value = signers)
            "An archive was verified"
        }
    }

    fun rejected(digest: ArchiveDigest, failure: Any) {
        write(LogLevel.Warn) {
            field(name = DIGEST, value = digest.hex)
            field(name = FAILURE, value = failure.toString())
            "The verification of an archive failed"
        }
    }

    fun disabled(digest: ArchiveDigest, reason: String) {
        write(LogLevel.Warn) {
            field(name = DIGEST, value = digest.hex)
            field(name = "reason", value = shownReason(reason))
            "An archive was accepted without verification"
        }
    }

    private inline fun write(level: LogLevel, crossinline event: LogEventBuilder.() -> String) {
        val isEnabled = isolated { logger.isEnabled(level) }.getOrDefault(false)
        if (!isEnabled) return
        val _ = isolated { logger.log(level) { event() } }
    }
}
