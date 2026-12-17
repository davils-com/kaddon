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

package com.davils.kaddon.archive.fixture

import com.davils.kaddon.archive.Archive
import com.davils.kaddon.archive.ArchiveFailure
import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.LimitsBuilder
import com.davils.kaddon.archive.archiveReader
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.testing.TestArchives
import com.davils.kaddon.testing.TestManifests
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString

internal const val ADDON: String = "com.acme.billing"
internal const val CLASS: String = "com/acme/billing/Billing.class"

internal val MANIFEST: AddonManifest = TestManifests.manifest(ADDON)

internal val ENCODED_MANIFEST: ByteString = TestManifests.encoded(MANIFEST)

internal val CONTENT: ByteString = "class Billing".encodeToByteString()

internal val CLASSES: Map<String, ByteString> = mapOf(CLASS to CONTENT)

internal suspend fun readOf(bytes: ByteString, block: LimitsBuilder.() -> Unit = {}): Outcome<Archive, ArchiveFailure> {
    val reader = archiveReader { limits(block) }
    return reader.read(ArchiveSource.of(bytes))
}

internal suspend fun failureOf(bytes: ByteString, block: LimitsBuilder.() -> Unit = {}): ArchiveFailure? =
    readOf(bytes, block).failureOrNull()

internal suspend fun archiveOf(bytes: ByteString): Archive {
    val read = readOf(bytes)
    return read.succeeded()
}

internal fun <T> Outcome<T, *>.succeeded(): T = checkNotNull(getOrNull()) { "The outcome is a success" }

internal fun TestArchives.rawWithManifest(vararg entries: Pair<String, ByteString>): ByteString =
    rawArchive(listOf(Manifests.PATH to ENCODED_MANIFEST) + entries)
