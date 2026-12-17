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

package com.davils.kaddon.testing.fixture

import kotlinx.io.bytestring.ByteString
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

internal fun entriesOf(archive: ByteString): List<Pair<String, ByteString>> {
    val entries = mutableListOf<Pair<String, ByteString>>()
    ZipInputStream(ByteArrayInputStream(archive.toByteArray())).use { input ->
        generateSequence { input.nextEntry }.forEach { entry -> entries += entry.name to ByteString(input.readBytes()) }
    }
    return entries
}
