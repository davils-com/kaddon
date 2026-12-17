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

package com.davils.kaddon.testing.internal

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private val ENTRY_TIME: LocalDateTime = LocalDateTime.of(2026, 1, 1, 0, 0)

internal fun entriesOf(archive: ByteArray): List<Pair<String, ByteArray>> {
    val entries = mutableListOf<Pair<String, ByteArray>>()
    ZipInputStream(ByteArrayInputStream(archive)).use { input ->
        generateSequence { input.nextEntry }.forEach { entry -> entries += entry.name to input.readBytes() }
    }
    return entries
}

internal fun archiveOf(entries: List<Pair<String, ByteArray>>): ByteArray {
    val bytes = ByteArrayOutputStream()
    ZipOutputStream(bytes).use { output ->
        entries.forEach { (name, content) ->
            val entry = ZipEntry(name)
            entry.timeLocal = ENTRY_TIME
            output.putNextEntry(entry)
            output.write(content)
            output.closeEntry()
        }
    }
    return bytes.toByteArray()
}
