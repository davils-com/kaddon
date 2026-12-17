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

package com.davils.kaddon.archive

import com.davils.kaddon.archive.fixture.CLASS
import com.davils.kaddon.archive.fixture.CLASSES
import com.davils.kaddon.archive.fixture.CONTENT
import com.davils.kaddon.archive.fixture.ENCODED_MANIFEST
import com.davils.kaddon.archive.fixture.MANIFEST
import com.davils.kaddon.archive.fixture.archiveOf
import com.davils.kaddon.archive.fixture.failureOf
import com.davils.kaddon.archive.fixture.rawWithManifest
import com.davils.kaddon.archive.fixture.readOf
import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.testing.TestArchives
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.testing.isSafeToShow
import com.davils.krypt.core.algorithm.DigestAlgorithm
import com.davils.krypt.primitive.Crypto
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.byteArray
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.io.bytestring.ByteString

private const val ITERATIONS: Int = 200
private const val BOMB: Int = 4_194_304
private const val SMALL: Int = 1_024
private const val ENTRIES: Int = 2
private const val RATIO: Int = 1_000
private const val MAX_RANDOM: Int = 4_096

private val NOTHING: ByteString = ByteString()
private val ZEROS: ByteString = ByteString(ByteArray(BOMB))

class ArchiveContentTest : FunSpec({
    context("reading an archive") {
        test("gives its entries, its manifest and its digest") {
            val archives = TestArchives.create()
            val bytes = archives.archive(MANIFEST, CLASSES)
            val archive = archiveOf(bytes)
            val digest = Crypto().digests.digest(bytes, DigestAlgorithm.Sha256)
            archive.bytes shouldBe bytes
            archive.digest shouldBe ArchiveDigest.of(digest)
            archive.manifest shouldBe MANIFEST
            archive.entries.keys shouldBe setOf("META-INF/MANIFEST.MF", Manifests.PATH, CLASS)
            archive.entries[CLASS] shouldBe CONTENT
            archive.entries[Manifests.PATH] shouldBe ENCODED_MANIFEST
            archive.toString() shouldBe
                "Archive(digest=sha256:${archive.digest.hex}, entries=3, addon=com.acme.billing, version=1.0.0)"
        }

        test("leaves out empty directories but counts them") {
            val archives = TestArchives.create()
            val bytes = archives.rawWithManifest("com/" to NOTHING, "com/acme/" to NOTHING, CLASS to CONTENT)
            archiveOf(bytes).entries.keys shouldBe setOf(Manifests.PATH, CLASS)
            failureOf(bytes) { entries = ENTRIES } shouldBe ArchiveFailure.OverLimit(LimitKind.Entries, entry = null)
        }

        test("refuses a directory with content") {
            val archives = TestArchives.create()
            failureOf(archives.rawWithManifest("com/" to CONTENT)) shouldBe ArchiveFailure.Malformed
        }

        test("refuses a nested archive") {
            val archives = TestArchives.create()
            listOf("lib/inner.jar", "lib/INNER.ZIP", "a.war", "a.ear", "java.base.jmod").forEach { name ->
                failureOf(archives.rawWithManifest(name to CONTENT)) shouldBe ArchiveFailure.Nested("\"$name\"")
            }
        }

        test("refuses an encrypted entry") {
            val archives = TestArchives.create()
            val bytes = archives.withEncryptedEntry(archives.archive(MANIFEST, CLASSES), CLASS)
            failureOf(bytes) shouldBe ArchiveFailure.Encrypted
            val first = archives.withEncryptedEntry(archives.archive(MANIFEST, CLASSES), "META-INF/MANIFEST.MF")
            failureOf(first) shouldBe ArchiveFailure.Encrypted
        }

        test("refuses an archive cut short") {
            val archives = TestArchives.create()
            val bytes = archives.archive(MANIFEST, CLASSES)
            val cut = bytes.substring(startIndex = 0, endIndex = bytes.size / 2)
            failureOf(cut) shouldBe ArchiveFailure.Malformed
        }

        test("finds no manifest in bytes that are no archive") {
            failureOf(NOTHING) shouldBe ArchiveFailure.MissingManifest
            failureOf(CONTENT) shouldBe ArchiveFailure.MissingManifest
        }

        test("never throws and shows nothing unsafe, whatever the bytes") {
            val sizes = Arb.int(0..MAX_RANDOM)
            checkAll(ITERATIONS, Arb.byteArray(sizes, Arb.byte())) { bytes ->
                val read = readOf(ByteString(bytes))
                isSafeToShow(read.toString()) shouldBe true
            }
        }

        test("never throws on an archive with a byte changed") {
            val archives = TestArchives.create()
            val bytes = archives.archive(MANIFEST, CLASSES)
            checkAll(ITERATIONS, Arb.int(0 until bytes.size), Arb.byte()) { at, value ->
                val changed = bytes.toByteArray()
                changed[at] = value
                val read = readOf(ByteString(changed))
                isSafeToShow(read.toString()) shouldBe true
            }
        }
    }

    context("the limits of a reader") {
        test("refuse a zip bomb by its ratio") {
            val archives = TestArchives.create()
            val bytes = archives.rawWithManifest(CLASS to ZEROS)
            failureOf(bytes) shouldBe ArchiveFailure.OverLimit(LimitKind.Ratio, entry = null)
        }

        test("refuse too many bytes in all entries") {
            val archives = TestArchives.create()
            val bytes = archives.rawWithManifest(CLASS to ZEROS)
            failureOf(bytes) {
                ratio = RATIO
                totalBytes = BOMB
            } shouldBe ArchiveFailure.OverLimit(LimitKind.TotalBytes, entry = null)
        }

        test("refuse an entry larger than its limit") {
            val archives = TestArchives.create()
            val bytes = archives.rawWithManifest(CLASS to ZEROS)
            failureOf(bytes) {
                ratio = RATIO
                entryBytes = SMALL
            } shouldBe ArchiveFailure.OverLimit(LimitKind.EntryBytes, "\"$CLASS\"")
        }

        test("accept an archive at its limits") {
            val archives = TestArchives.create()
            val bytes = archives.rawWithManifest(CLASS to ZEROS)
            val read = readOf(bytes) {
                ratio = RATIO
                entryBytes = BOMB
                totalBytes = BOMB + ENCODED_MANIFEST.size
                archiveBytes = bytes.size
            }
            val entries = read.getOrNull()?.entries.orEmpty()
            entries[CLASS] shouldBe ZEROS
        }

        test("refuse more bytes than the archive may have") {
            val archives = TestArchives.create()
            val bytes = archives.archive(MANIFEST, CLASSES)
            val failure = failureOf(bytes) { archiveBytes = bytes.size - 1 }
            failure shouldBe ArchiveFailure.Unreadable(SourceFailure.TooLarge)
        }
    }
})
