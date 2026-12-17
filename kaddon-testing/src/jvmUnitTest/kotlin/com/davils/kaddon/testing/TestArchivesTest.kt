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
import com.davils.kaddon.testing.fixture.read
import com.davils.kaddon.testing.fixture.sample
import com.davils.kaddon.testing.fixture.x509Of
import com.davils.kore.core.outcome.Outcome
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.time.Clock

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
