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

import com.davils.kaddon.archive.ArchiveFailure
import com.davils.kaddon.archive.ArchiveLimits
import com.davils.kaddon.archive.LimitKind
import kotlinx.io.bytestring.ByteString
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry

private const val BUFFER_BYTES: Int = 8_192
private const val END: Int = -1

internal class EntryReading(private val bytes: ByteArray, private val limits: ArchiveLimits) {
    private val entries: MutableMap<String, ByteString> = linkedMapOf()
    private val names: MutableSet<String> = hashSetOf()
    private val folded: MutableSet<String> = hashSetOf()
    private val buffer: ByteArray = ByteArray(BUFFER_BYTES)
    private val ratioBudget: Long = limits.ratio.toLong() * bytes.size
    private var count: Int = 0
    private var total: Long = 0L

    fun read(): Map<String, ByteString> {
        ZipReading(bytes).use { zip ->
            generateSequence { nextOf(zip) }.forEach { entry -> take(zip, entry) }
        }
        return entries
    }

    private fun nextOf(zip: ZipReading): ZipEntry? {
        if (zip.isNextEncrypted) throw Refusal(ArchiveFailure.Encrypted)
        return zip.nextEntry
    }

    private fun take(zip: ZipReading, entry: ZipEntry) {
        refusalOf(entry)?.let { failure -> throw Refusal(failure) }
        if (entry.isDirectory) return checkEmpty(zip)
        entries[entry.name] = contentOf(zip, entry.name)
    }

    private fun refusalOf(entry: ZipEntry): ArchiveFailure? {
        count += 1
        val name = entry.name
        val isOverCount = count > limits.entries
        val isNested = !entry.isDirectory && isNested(name)
        return ArchiveFailure.OverLimit(LimitKind.Entries, entry = null).takeIf { isOverCount }
            ?: refusalOf(name, limits)
            ?: uniquenessOf(name)
            ?: name.takeIf { isNested }?.let { nested -> ArchiveFailure.Nested(shown(nested)) }
    }

    private fun uniquenessOf(name: String): ArchiveFailure? {
        val isDuplicate = !names.add(name)
        if (isDuplicate) return ArchiveFailure.Duplicate(shown(name))
        val isCollision = !folded.add(foldedOf(name))
        return name.takeIf { isCollision }?.let { collision -> ArchiveFailure.Collision(shown(collision)) }
    }

    private fun checkEmpty(zip: ZipReading) {
        if (zip.read() != END) throw Refusal(ArchiveFailure.Malformed)
    }

    private fun contentOf(zip: ZipReading, name: String): ByteString {
        val output = ByteArrayOutputStream()
        var size = 0L
        var read = zip.read(buffer)
        while (read != END) {
            size += read
            total += read
            if (size > limits.entryBytes) throw Refusal(ArchiveFailure.OverLimit(LimitKind.EntryBytes, shown(name)))
            checkTotal()
            output.write(buffer, 0, read)
            read = zip.read(buffer)
        }
        return ByteString(output.toByteArray())
    }

    private fun checkTotal() {
        if (total > limits.totalBytes) throw Refusal(ArchiveFailure.OverLimit(LimitKind.TotalBytes, entry = null))
        if (total > ratioBudget) throw Refusal(ArchiveFailure.OverLimit(LimitKind.Ratio, entry = null))
    }
}
