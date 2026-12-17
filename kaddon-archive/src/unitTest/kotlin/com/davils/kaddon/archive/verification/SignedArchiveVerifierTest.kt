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

package com.davils.kaddon.archive.verification

import com.davils.kaddon.archive.Archive
import com.davils.kaddon.archive.ArchiveEvent
import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.archiveReader
import com.davils.kaddon.archive.fixture.BrokenClock
import com.davils.kaddon.archive.fixture.CLASS
import com.davils.kaddon.archive.fixture.CLASSES
import com.davils.kaddon.archive.fixture.CONTENT
import com.davils.kaddon.archive.fixture.MANIFEST
import com.davils.kaddon.archive.fixture.TRUSTED_BLOCK
import com.davils.kaddon.archive.fixture.TRUSTED_SIGNATURE
import com.davils.kaddon.archive.fixture.ThrowingVerifier
import com.davils.kaddon.archive.fixture.anchorsOf
import com.davils.kaddon.archive.fixture.archiveOf
import com.davils.kaddon.archive.fixture.blockOf
import com.davils.kaddon.archive.fixture.entryOf
import com.davils.kaddon.archive.fixture.readOf
import com.davils.kaddon.archive.fixture.revocationOf
import com.davils.kaddon.archive.fixture.strangerOf
import com.davils.kaddon.archive.fixture.succeeded
import com.davils.kaddon.archive.fixture.verifierOf
import com.davils.kaddon.archive.fixture.withScope
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.TestArchives
import com.davils.kaddon.testing.recorderOf
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.kheck.LogLevel
import com.davils.kore.testing.isSafeToShow
import com.davils.krypt.cms.CmsFailure
import com.davils.krypt.core.algorithm.SignatureAlgorithm
import com.davils.krypt.core.encoding.Hex
import com.davils.krypt.core.environment
import com.davils.krypt.core.policy.cryptoPolicy
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.x509.Certificates
import com.davils.krypt.x509.path.PathFailure
import com.davils.krypt.x509.path.RevocationStatus
import com.davils.krypt.x509.path.TrustAnchor
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString

private const val HIDDEN: String = "com/acme/billing/Hidden.class"
private const val EXTRA: String = "com/acme/billing/Extra.class"
private const val ITERATIONS: Int = 100
private const val INVERTED: Int = 0xFF

private val OTHER: ByteString = "class Other".encodeToByteString()

private suspend fun signedOf(archives: TestArchives): ByteString =
    archives.sign(archives.archive(MANIFEST, CLASSES), archives.trusted)

private suspend fun verify(bytes: ByteString, verifier: ArchiveVerifier): Outcome<Verification, VerificationFailure> =
    verifier.verify(archiveOf(bytes))

private suspend fun failureOf(bytes: ByteString, verifier: ArchiveVerifier): VerificationFailure? =
    verify(bytes, verifier).failureOrNull()

class SignedArchiveVerifierTest : FunSpec({
    context("an archive whose every entry a trusted signer signed") {
        test("is verified with the identity of its signer") {
            val archives = TestArchives.create()
            val bytes = signedOf(archives)
            val verification = verify(bytes, verifierOf(archives)).succeeded()
            val signer = archives.trusted.certificate
            verification.digest shouldBe archiveOf(bytes).digest
            verification.verifier shouldBe "signed"
            verification.isVerified shouldBe true
            val identity = verification.signers.single()
            identity.subject shouldBe signer.subject
            identity.issuer shouldBe signer.issuer
            identity.serial shouldBe signer.serialNumber
            identity.fingerprint shouldBe Certificates(Crypto()).fingerprint(signer)
            identity.path.first() shouldBe signer
            identity.anchor shouldBe TrustAnchor.of(archives.anchor)
            isSafeToShow(identity.toString()) shouldBe true
        }

        test("is verified without a revocation checker") {
            val archives = TestArchives.create()
            val verifier = SignedArchiveVerifier(anchors = anchorsOf(archives.anchor), revocation = null)
            failureOf(signedOf(archives), verifier) shouldBe null
            verifier.toString() shouldBe "SignedArchiveVerifier(revocation=false)"
            verifierOf(archives).toString() shouldBe "SignedArchiveVerifier(revocation=true)"
        }

        test("is verified with an empty directory added after signing, which carries nothing") {
            val archives = TestArchives.create()
            val bytes = archives.withEntry(signedOf(archives), "com/acme/billing/", ByteString())
            failureOf(bytes, verifierOf(archives)) shouldBe null
        }

        test("signed by two trusted signers is verified with both, ordered by fingerprint") {
            val archives = TestArchives.create()
            val bytes = archives.sign(signedOf(archives), archives.untrusted)
            val verifier = SignedArchiveVerifier(anchorsOf(archives.anchor, strangerOf(archives)), revocation = null)
            val signers = verify(bytes, verifier).succeeded().signers
            signers shouldHaveSize 2
            val fingerprints = signers.map { signer -> Hex.encode(signer.fingerprint) }
            fingerprints shouldBe fingerprints.sorted()
        }
    }

    context("an archive without a valid signature") {
        test("that is not signed is refused") {
            val archives = TestArchives.create()
            failureOf(archives.archive(MANIFEST, CLASSES), verifierOf(archives)) shouldBe VerificationFailure.Unsigned
        }

        test("with a signature file but no block, or a block but no file, is refused") {
            val archives = TestArchives.create()
            val signed = signedOf(archives)
            failureOf(archives.withoutEntry(signed, TRUSTED_BLOCK), verifierOf(archives)) shouldBe
                VerificationFailure.Malformed
            failureOf(archives.withoutEntry(signed, TRUSTED_SIGNATURE), verifierOf(archives)) shouldBe
                VerificationFailure.Malformed
        }

        test("with a block that is no signature of one signer is refused") {
            val archives = TestArchives.create()
            val signed = signedOf(archives)
            val garbage = archives.withEntry(signed, TRUSTED_BLOCK, CONTENT)
            failureOf(garbage, verifierOf(archives)) shouldBe VerificationFailure.Malformed
            val twice = blockOf(entryOf(signed, TRUSTED_SIGNATURE), signers = 2)
            failureOf(archives.withEntry(signed, TRUSTED_BLOCK, twice), verifierOf(archives)) shouldBe
                VerificationFailure.Malformed
        }

        test("with more signatures than the limit is refused") {
            val archives = TestArchives.create()
            val many = (1..9).fold(signedOf(archives)) { bytes, index ->
                archives.withEntry(bytes, "META-INF/S$index.SF", CONTENT)
            }
            failureOf(many, verifierOf(archives)) shouldBe VerificationFailure.TooManySigners
        }

        test("whose signature file changed is refused by krypt") {
            val archives = TestArchives.create()
            val bytes = archives.withEntry(signedOf(archives), TRUSTED_SIGNATURE, CONTENT)
            failureOf(bytes, verifierOf(archives)) shouldBe
                VerificationFailure.SignatureRefused(CmsFailure.DigestMismatch)
        }

        test("signed with an algorithm the policy forbids is refused") {
            val archives = TestArchives.create()
            val policy = cryptoPolicy { forbid(SignatureAlgorithm.EcdsaSha256) }
            val crypto = Crypto(environment { this.policy = policy })
            failureOf(signedOf(archives), verifierOf(archives, crypto = crypto)) shouldBe
                VerificationFailure.SignatureRefused(CmsFailure.AlgorithmNotPermitted)
        }

        test("whose signature file is no manifest is refused") {
            val archives = TestArchives.create()
            val broken = "no header\n".encodeToByteString()
            val signed = archives.withEntry(signedOf(archives), TRUSTED_SIGNATURE, broken)
            val bytes = archives.withEntry(signed, TRUSTED_BLOCK, blockOf(broken, signers = 1))
            failureOf(bytes, verifierOf(archives)) shouldBe VerificationFailure.Malformed
        }

        test("whose manifest of the JAR cannot be read is refused") {
            val archives = TestArchives.create()
            val broken = "no header\n".encodeToByteString()
            val bytes = archives.withEntry(signedOf(archives), "META-INF/MANIFEST.MF", broken)
            failureOf(bytes, verifierOf(archives)) shouldBe VerificationFailure.Malformed
        }
    }

    context("an archive changed after it was signed") {
        test("with an entry whose content changed is refused as tampered") {
            val archives = TestArchives.create()
            val bytes = archives.withEntry(signedOf(archives), CLASS, OTHER)
            failureOf(bytes, verifierOf(archives)) shouldBe VerificationFailure.Tampered
        }

        test("with a signed entry removed is refused, which the JDK alone accepts") {
            val archives = TestArchives.create()
            val bytes = archives.withoutEntry(signedOf(archives), CLASS)
            failureOf(bytes, verifierOf(archives)) shouldBe VerificationFailure.MissingEntry("\"$CLASS\"")
        }

        test("with an entry added is refused as partially signed") {
            val archives = TestArchives.create()
            val bytes = archives.withEntry(signedOf(archives), EXTRA, OTHER)
            failureOf(bytes, verifierOf(archives)) shouldBe VerificationFailure.PartiallySigned("\"$EXTRA\"")
            val inMetaInf = archives.withEntry(signedOf(archives), "META-INF/services/evil", OTHER)
            failureOf(inMetaInf, verifierOf(archives)) shouldBe
                VerificationFailure.PartiallySigned("\"META-INF/services/evil\"")
            val nested = archives.withEntry(signedOf(archives), "META-INF/nested/ROGUE.SF", OTHER)
            failureOf(nested, verifierOf(archives)) shouldBe
                VerificationFailure.PartiallySigned("\"META-INF/nested/ROGUE.SF\"")
        }

        test("with an entry before the manifest, which the JDK never verifies, is refused") {
            val archives = TestArchives.create()
            val bytes = archives.withLeadingEntry(signedOf(archives), HIDDEN, OTHER)
            failureOf(bytes, verifierOf(archives)) shouldBe VerificationFailure.PartiallySigned("\"$HIDDEN\"")
        }

        test("with an entry added and signed by another signer is refused as mixed") {
            val archives = TestArchives.create()
            val added = archives.withEntry(signedOf(archives), EXTRA, OTHER)
            val bytes = archives.sign(added, archives.untrusted)
            val verifier = SignedArchiveVerifier(anchorsOf(archives.anchor, strangerOf(archives)), revocation = null)
            failureOf(bytes, verifier) shouldBe VerificationFailure.MixedSigners
        }

        test("with a byte changed never verifies other entries than it was signed with") {
            val archives = TestArchives.create()
            val bytes = signedOf(archives)
            val original = archiveOf(bytes).entries
            val verifier = verifierOf(archives)
            checkAll(ITERATIONS, Arb.int(0 until bytes.size), Arb.byte()) { at, value ->
                val changed = bytes.toByteArray()
                changed[at] = value
                val archive = readOf(ByteString(changed)).getOrNull()
                val verification = archive?.let { found -> verifier.verify(found) }
                val isVerified = verification is Outcome.Success
                val isSame = archive?.entries == original
                (isVerified && !isSame) shouldBe false
            }
        }

        test("with any one byte inverted never verifies other entries than it was signed with") {
            val archives = TestArchives.create()
            val bytes = signedOf(archives)
            val original = archiveOf(bytes).entries
            val verifier = verifierOf(archives)
            val forged = (0 until bytes.size).filter { at ->
                val changed = bytes.toByteArray()
                changed[at] = (changed[at].toInt() xor INVERTED).toByte()
                val archive = readOf(ByteString(changed)).getOrNull()
                val verification = archive?.let { found -> verifier.verify(found) }
                verification is Outcome.Success && archive.entries != original
            }
            forged shouldBe emptyList()
        }
    }

    context("an archive and its bytes") {
        test("that do not hold the same entries are refused") {
            val archives = TestArchives.create()
            val bytes = signedOf(archives)
            val read = archiveOf(bytes)
            val removed = read.entries - CLASS
            val fewer = Archive(bytes = bytes, digest = read.digest, entries = removed, manifest = read.manifest)
            failureOf(fewer, verifierOf(archives)) shouldBe VerificationFailure.UnknownEntry("\"$CLASS\"")
            val added = read.entries + (EXTRA to OTHER)
            val more = Archive(bytes = bytes, digest = read.digest, entries = added, manifest = read.manifest)
            failureOf(more, verifierOf(archives)) shouldBe VerificationFailure.UnknownEntry("\"$EXTRA\"")
        }
    }

    context("the signer of an archive") {
        test("that leads to no trusted anchor is refused") {
            val archives = TestArchives.create()
            val bytes = archives.sign(archives.archive(MANIFEST, CLASSES), archives.untrusted)
            failureOf(bytes, verifierOf(archives)) shouldBe VerificationFailure.Untrusted(PathFailure.NoTrustedPath)
            val none = SignedArchiveVerifier(anchorsOf(), revocation = null)
            failureOf(signedOf(archives), none) shouldBe VerificationFailure.Untrusted(PathFailure.NoTrustedPath)
        }

        test("whose certificate expired is refused") {
            val archives = TestArchives.create()
            val bytes = archives.sign(archives.archive(MANIFEST, CLASSES), archives.expired)
            failureOf(bytes, verifierOf(archives)) shouldBe VerificationFailure.Expired
        }

        test("that is revoked or of unknown status is refused") {
            val archives = TestArchives.create()
            val bytes = signedOf(archives)
            failureOf(bytes, verifierOf(archives, RevocationStatus.Revoked)) shouldBe VerificationFailure.Revoked
            failureOf(bytes, verifierOf(archives, RevocationStatus.Unknown)) shouldBe
                VerificationFailure.Untrusted(PathFailure.RevocationUnknown)
            val throwing = SignedArchiveVerifier(
                anchors = anchorsOf(archives.anchor),
                revocation = { _, _, _, _ -> error("secret") },
            )
            failureOf(bytes, throwing) shouldBe VerificationFailure.Untrusted(PathFailure.RevocationUnknown)
        }

        test("is refused with the class of what the anchors or the clock threw") {
            val archives = TestArchives.create()
            val bytes = signedOf(archives)
            val anchors = SignedArchiveVerifier(anchors = { error("secret") }, revocation = null)
            failureOf(bytes, anchors) shouldBe VerificationFailure.Faulted(IllegalStateException::class)
            val clock = SignedArchiveVerifier(anchorsOf(archives.anchor), revocation = null, clock = BrokenClock)
            failureOf(bytes, clock) shouldBe VerificationFailure.Faulted(IllegalStateException::class)
            failureOf(bytes, clock)?.toString() shouldBe "Faulted(cause=IllegalStateException)"
        }

        test("is checked against the anchors trusted at the time of the verification") {
            val archives = TestArchives.create()
            val bytes = signedOf(archives)
            val trusted = revocationOf(RevocationStatus.Good)
            val anchors = TrustAnchors { listOf(TrustAnchor.of(archives.anchor)) }
            val verifier = SignedArchiveVerifier(anchors = anchors, revocation = trusted)
            failureOf(bytes, verifier) shouldBe null
        }
    }

    context("a reader that verifies") {
        test("publishes what it verified and what it refused and logs it") {
            withScope { scope ->
                val archives = TestArchives.create()
                val bytes = archives.sign(archives.archive(MANIFEST, CLASSES), archives.trusted)
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, ArchiveEvent.TOPIC)
                val logger = RecordingLogger()
                val reader = archiveReader {
                    events = bus
                    this.logger = logger
                }
                val archive = reader.read(ArchiveSource.of(bytes)).succeeded()
                val verified = reader.verify(archive, verifierOf(archives))
                val refused = reader.verify(archive, ThrowingVerifier)
                verified.succeeded().signers.size shouldBe 1
                refused.failureOrNull() shouldBe VerificationFailure.Faulted(IllegalStateException::class)
                val events = recorder.awaitCount(3).map { envelope -> envelope.payload }
                events.drop(1) shouldBe listOf(
                    ArchiveEvent.Verified(digest = archive.digest, verifier = "signed", signers = 1, isVerified = true),
                    ArchiveEvent.Rejected(archive.digest, VerificationFailure.Faulted(IllegalStateException::class)),
                )
                logger.records.map { record -> record.message } shouldBe listOf(
                    "An archive was read",
                    "An archive was verified",
                    "The verification of an archive failed",
                )
                val levels = logger.records.map { record -> record.level }
                levels shouldBe listOf(LogLevel.Debug, LogLevel.Info, LogLevel.Warn)
            }
        }
    }
})

private suspend fun failureOf(archive: Archive, verifier: ArchiveVerifier): VerificationFailure? =
    verifier.verify(archive).failureOrNull()
