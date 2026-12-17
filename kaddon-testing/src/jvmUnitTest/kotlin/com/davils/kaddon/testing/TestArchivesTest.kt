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

package com.davils.kaddon.testing

import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.manifest.codec.JsonManifestCodec
import com.davils.kaddon.testing.fixture.CLASS
import com.davils.kaddon.testing.fixture.CONTENT
import com.davils.kaddon.testing.fixture.EXTRA
import com.davils.kaddon.testing.fixture.OTHER
import com.davils.kaddon.testing.fixture.entriesOf
import com.davils.kaddon.testing.fixture.read
import com.davils.kaddon.testing.fixture.sample
import com.davils.kaddon.testing.fixture.x509Of
import com.davils.kore.core.outcome.Outcome
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.io.bytestring.ByteString
import java.util.zip.ZipException
import kotlin.time.Clock

private const val BOMB: Int = 1_048_576
private const val RATIO: Int = 100
private const val UNCHANGED: Int = 3

private val EMPTY: ByteString = ByteString()

class TestArchivesTest : FunSpec({
    context("an unsigned archive") {
        test("holds the manifest of the addon and its entries without a signer") {
            with(sample()) {
                val read = read(unsigned)
                read.contents.keys.toList() shouldBe listOf(Manifests.PATH, CLASS)
                val decoded = JsonManifestCodec().decode(read.contents.getValue(Manifests.PATH))
                decoded.shouldBeInstanceOf<Outcome.Success<*>>().value shouldBe manifest
                read.signers.values.all { found -> found.isEmpty() } shouldBe true
            }
        }

        test("is built the same way every time") {
            with(sample()) {
                archives.archive(manifest, mapOf(CLASS to CONTENT)) shouldBe unsigned
            }
        }

        test("holds exactly the entries it is given") {
            with(sample()) {
                val raw = archives.archive(mapOf(CLASS to CONTENT))
                read(raw).contents shouldBe mapOf(CLASS to CONTENT)
                read(archives.archive(manifest)).contents.keys shouldBe setOf(Manifests.PATH)
                val named = mapOf(Manifests.PATH to CONTENT)
                shouldThrow<IllegalArgumentException> { archives.archive(manifest, named) }
            }
        }
    }

    context("a signed archive") {
        test("names its signer for every entry") {
            with(sample()) {
                val signed = archives.sign(unsigned, archives.trusted)
                val read = read(signed)
                read.contents.keys.toList() shouldBe listOf(Manifests.PATH, CLASS)
                read.contents.getValue(CLASS) shouldBe CONTENT
                val trusted = listOf(archives.trusted.certificate.encoded)
                read.signers shouldBe mapOf(Manifests.PATH to trusted, CLASS to trusted)
            }
        }

        test("carries the chain of its signer up to the anchor of its authority") {
            with(sample()) {
                archives.trusted.chain.last() shouldBe archives.anchor
                archives.expired.chain.last() shouldBe archives.anchor
                (archives.untrusted.chain.last() == archives.anchor) shouldBe false
                val now = Clock.System.now().toEpochMilliseconds()
                (x509Of(archives.expired).notAfter.time < now) shouldBe true
                (x509Of(archives.trusted).notAfter.time > now) shouldBe true
                val signed = archives.sign(unsigned, archives.expired)
                read(signed).signers.getValue(CLASS) shouldBe listOf(archives.expired.certificate.encoded)
            }
        }

        test("covers names longer than a line of the manifest and outside ASCII") {
            with(sample()) {
                val long = "com/acme/billing/" + "ünterlänge/".repeat(10) + "Billing.class"
                val signed = archives.sign(archives.archive(manifest, mapOf(long to CONTENT)), archives.untrusted)
                read(signed).signers.getValue(long) shouldBe listOf(archives.untrusted.certificate.encoded)
            }
        }
    }

    context("an archive changed after it was signed") {
        test("holds an added entry that no signer covers") {
            with(sample()) {
                val signed = archives.sign(unsigned, archives.trusted)
                val partly = archives.withEntry(signed, EXTRA, OTHER)
                val read = read(partly)
                read.contents.getValue(EXTRA) shouldBe OTHER
                read.signers.getValue(EXTRA) shouldBe emptyList()
                read.signers.getValue(CLASS) shouldBe listOf(archives.trusted.certificate.encoded)
            }
        }

        test("fails the verification of a replaced entry") {
            with(sample()) {
                val signed = archives.sign(unsigned, archives.trusted)
                val tampered = archives.withEntry(signed, CLASS, OTHER)
                shouldThrow<SecurityException> { read(tampered) }
            }
        }

        test("keeps the signatures of earlier signers when it is signed again") {
            with(sample()) {
                val signed = archives.sign(unsigned, archives.trusted)
                val twice = archives.sign(archives.withEntry(signed, EXTRA, OTHER), archives.untrusted)
                val read = read(twice)
                val trusted = archives.trusted.certificate.encoded
                val untrusted = archives.untrusted.certificate.encoded
                read.signers.getValue(CLASS).toSet() shouldBe setOf(trusted, untrusted)
                read.signers.getValue(EXTRA) shouldBe listOf(untrusted)
                val again = read(archives.sign(twice, archives.trusted))
                again.signers.getValue(EXTRA).toSet() shouldBe setOf(trusted, untrusted)
            }
        }
    }

    context("a raw archive") {
        test("holds exactly the entries it is given, in their order and with repeated names") {
            with(sample()) {
                val entries = listOf(CLASS to CONTENT, "../escape.txt" to OTHER, CLASS to OTHER, "com/" to EMPTY)
                entriesOf(archives.rawArchive(entries)) shouldBe entries
                entriesOf(archives.rawArchive(emptyList())) shouldBe emptyList()
            }
        }

        test("compresses a content that repeats itself to a fraction of its size") {
            with(sample()) {
                val zeros = ByteString(ByteArray(BOMB))
                val bomb = archives.rawArchive(listOf(CLASS to zeros))
                (bomb.size < BOMB / RATIO) shouldBe true
                entriesOf(bomb) shouldBe listOf(CLASS to zeros)
            }
        }
    }

    context("an archive rearranged after it was signed") {
        test("hides a leading entry and every signature from a verifying reader") {
            with(sample()) {
                val signed = archives.sign(unsigned, archives.trusted)
                val hidden = archives.withLeadingEntry(signed, EXTRA, OTHER)
                entriesOf(hidden).first() shouldBe (EXTRA to OTHER)
                val read = read(hidden)
                read.contents.keys.toList() shouldBe listOf(EXTRA, Manifests.PATH, CLASS)
                read.signers.values.all { found -> found.isEmpty() } shouldBe true
            }
        }

        test("loses every entry of a removed name and keeps the others") {
            with(sample()) {
                val signed = archives.sign(unsigned, archives.trusted)
                val names = entriesOf(archives.withoutEntry(signed, "META-INF/TRUSTED.SF")).map { (name, _) -> name }
                names shouldBe listOf("META-INF/MANIFEST.MF", "META-INF/TRUSTED.EC", Manifests.PATH, CLASS)
            }
        }

        test("marks an entry as encrypted, which a reader of the JDK refuses") {
            with(sample()) {
                val marked = archives.withEncryptedEntry(unsigned, CLASS)
                shouldThrow<ZipException> { entriesOf(marked) }
                entriesOf(archives.withEncryptedEntry(unsigned, EXTRA)).size shouldBe UNCHANGED
            }
        }
    }

    context("the archives and their signers") {
        test("show the names of the signers") {
            with(sample()) {
                archives.trusted.name shouldBe "TRUSTED"
                archives.trusted.toString() shouldBe "TestSigner(TRUSTED)"
                val foreign = TestArchives.create()
                shouldThrow<IllegalArgumentException> { archives.sign(unsigned, foreign.trusted) }
                archives.toString() shouldBe "TestArchives(signers=[TestSigner(TRUSTED), TestSigner(EXPIRED), " +
                    "TestSigner(STRANGER)])"
            }
        }
    }
})
