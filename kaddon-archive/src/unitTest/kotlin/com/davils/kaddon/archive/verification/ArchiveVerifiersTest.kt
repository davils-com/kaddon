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
import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.archive.ArchiveEvent
import com.davils.kaddon.archive.Limits
import com.davils.kaddon.archive.fixture.CLASSES
import com.davils.kaddon.archive.fixture.MANIFEST
import com.davils.kaddon.archive.fixture.ThrowingVerifier
import com.davils.kaddon.archive.fixture.archiveOf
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
import com.davils.kore.kheck.record.LogValue
import com.davils.kore.testing.HostileFragments
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val REASON: String = "archives built by this pipeline in development"

private val Refusing: ArchiveVerifier = object : ArchiveVerifier {
    override suspend fun verify(archive: Archive): Outcome<Verification, VerificationFailure> =
        Outcome.Failure(VerificationFailure.NotPinned)
}

private fun pinning(vararg digests: ArchiveDigest): DigestPinning = DigestPinning(DigestAllowlist.of(digests.toSet()))

class ArchiveVerifiersTest : FunSpec({
    context("all of several verifiers") {
        test("accept an archive every one of them accepts, with all their signers") {
            val archives = TestArchives.create()
            val archive = archiveOf(archives.sign(archives.archive(MANIFEST, CLASSES), archives.trusted))
            val verifier = ArchiveVerifiers.allOf(verifierOf(archives), pinning(archive.digest))
            val verification = verifier.verify(archive).succeeded()
            verification.verifier shouldBe "allOf(signed, pinned)"
            verification.signers.size shouldBe 1
            verification.isVerified shouldBe true
            verifier.toString() shouldBe "AllOf(2 verifiers)"
        }

        test("refuse an archive with the first refusal") {
            val archives = TestArchives.create()
            val archive = archiveOf(archives.archive(MANIFEST, CLASSES))
            val verifier = ArchiveVerifiers.allOf(pinning(archive.digest), verifierOf(archives), Refusing)
            verifier.verify(archive).failureOrNull() shouldBe VerificationFailure.Unsigned
            val throwing = ArchiveVerifiers.allOf(ThrowingVerifier)
            throwing.verify(archive).failureOrNull() shouldBe VerificationFailure.Faulted(IllegalStateException::class)
        }

        test("are not verified if only an unverified verifier took part") {
            withScope { scope ->
                val archives = TestArchives.create()
                val archive = archiveOf(archives.archive(MANIFEST, CLASSES))
                val unverified = ArchiveVerifiers.unverified(REASON, testEventBus(scope))
                val verifier = ArchiveVerifiers.allOf(unverified)
                val verification = verifier.verify(archive).succeeded()
                verification.isVerified shouldBe false
                verification.verifier shouldBe "allOf(unverified)"
            }
        }

        test("need at least one verifier") {
            shouldThrow<IllegalArgumentException> { ArchiveVerifiers.allOf() }
        }
    }

    context("any of several verifiers") {
        test("accept an archive with the first that accepts it") {
            val archives = TestArchives.create()
            val archive = archiveOf(archives.archive(MANIFEST, CLASSES))
            val verifier = ArchiveVerifiers.anyOf(ThrowingVerifier, verifierOf(archives), pinning(archive.digest))
            val verification = verifier.verify(archive).succeeded()
            verification.verifier shouldBe "pinned"
            verification.signers shouldBe emptyList()
            verifier.toString() shouldBe "AnyOf(3 verifiers)"
        }

        test("refuse an archive none of them accepts, with every failure") {
            val archives = TestArchives.create()
            val archive = archiveOf(archives.archive(MANIFEST, CLASSES))
            val failure = ArchiveVerifiers.anyOf(ThrowingVerifier, verifierOf(archives), Refusing).verify(archive)
            val failures = listOf(
                VerificationFailure.Faulted(IllegalStateException::class),
                VerificationFailure.Unsigned,
                VerificationFailure.NotPinned,
            )
            failure.failureOrNull() shouldBe VerificationFailure.NoneAccepted(failures)
            failure.failureOrNull()?.toString() shouldBe
                "NoneAccepted(failures=[Faulted(cause=IllegalStateException), Unsigned, NotPinned])"
        }

        test("need at least one verifier") {
            shouldThrow<IllegalArgumentException> { ArchiveVerifiers.anyOf() }
        }
    }

    context("skipping verification") {
        test("accepts every archive, publishes that it did and warns every time") {
            withScope { scope ->
                val archives = TestArchives.create()
                val archive = archiveOf(archives.archive(MANIFEST, CLASSES))
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, ArchiveEvent.TOPIC)
                val logger = RecordingLogger()
                val verifier = ArchiveVerifiers.unverified(REASON, bus, logger)
                val first = verifier.verify(archive).getOrNull()
                val _ = verifier.verify(archive)
                first shouldBe Verification(
                    digest = archive.digest,
                    signers = emptyList(),
                    verifier = "unverified",
                    isVerified = false,
                )
                val events = recorder.awaitCount(2).map { envelope -> envelope.payload }
                val disabled = ArchiveEvent.VerificationDisabled(archive.digest, REASON)
                events shouldBe listOf(disabled, disabled)
                disabled.toString() shouldBe "VerificationDisabled(digest=${archive.digest}, reason=\"$REASON\")"
                logger.records.map { record -> record.level } shouldBe listOf(LogLevel.Warn, LogLevel.Warn)
                val record = logger.records.first()
                record.message shouldBe "An archive was accepted without verification"
                record.fields["reason"] shouldBe LogValue.Text("\"$REASON\"")
                verifier.toString() shouldBe "Unverified(reason=\"$REASON\")"
            }
        }

        test("needs a short reason of characters shown as they are") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val refused = listOf(
                    "",
                    " ",
                    "a".repeat(Limits.MAX_REASON_LENGTH + 1),
                    "development${HostileFragments.FORGED_LOG_LINE}",
                    "development${HostileFragments.RIGHT_TO_LEFT_OVERRIDE}",
                )
                refused.forEach { reason ->
                    shouldThrow<IllegalArgumentException> { ArchiveVerifiers.unverified(reason, bus) }
                }
                val _ = ArchiveVerifiers.unverified("a".repeat(Limits.MAX_REASON_LENGTH), bus)
            }
        }
    }
})
