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

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.archive.fixture.CLASSES
import com.davils.kaddon.archive.fixture.MANIFEST
import com.davils.kaddon.archive.fixture.anchorsOf
import com.davils.kaddon.archive.fixture.archiveOf
import com.davils.kaddon.archive.fixture.checkEquality
import com.davils.kaddon.archive.fixture.strangerOf
import com.davils.kaddon.archive.fixture.succeeded
import com.davils.kaddon.testing.TestArchives
import com.davils.kore.testing.isSafeToShow
import com.davils.krypt.cms.CmsFailure
import com.davils.krypt.core.encoding.Hex
import com.davils.krypt.x509.path.PathFailure
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.ByteString

private const val ENTRY: String = "\"com/A.class\""
private const val OTHER: String = "\"com/B.class\""
private const val SIGNED: String = "signed"

private val DIGEST: ArchiveDigest = ArchiveDigest.of(ByteString(ByteArray(ArchiveDigest.SIZE)))

class VerificationValuesTest : FunSpec({
    context("the failures of verification") {
        test("are equal by their values and show them") {
            checkEquality(
                VerificationFailure.SignatureRefused(CmsFailure.DigestMismatch),
                VerificationFailure.SignatureRefused(CmsFailure.DigestMismatch),
                VerificationFailure.SignatureRefused(CmsFailure.Malformed),
            )
            checkEquality(
                VerificationFailure.UnknownEntry(ENTRY),
                VerificationFailure.UnknownEntry(ENTRY),
                VerificationFailure.UnknownEntry(OTHER),
            )
            checkEquality(
                VerificationFailure.MissingEntry(ENTRY),
                VerificationFailure.MissingEntry(ENTRY),
                VerificationFailure.MissingEntry(OTHER),
            )
            checkEquality(
                VerificationFailure.PartiallySigned(ENTRY),
                VerificationFailure.PartiallySigned(ENTRY),
                VerificationFailure.PartiallySigned(OTHER),
            )
            checkEquality(
                VerificationFailure.Untrusted(PathFailure.Expired),
                VerificationFailure.Untrusted(PathFailure.Expired),
                VerificationFailure.Untrusted(PathFailure.Revoked),
            )
            checkEquality(
                VerificationFailure.Faulted(IllegalStateException::class),
                VerificationFailure.Faulted(IllegalStateException::class),
                VerificationFailure.Faulted(IllegalArgumentException::class),
            )
            checkEquality(
                VerificationFailure.NoneAccepted(listOf(VerificationFailure.Unsigned)),
                VerificationFailure.NoneAccepted(listOf(VerificationFailure.Unsigned)),
                VerificationFailure.NoneAccepted(emptyList()),
            )
            val shown = listOf(
                VerificationFailure.Unsigned to "Unsigned",
                VerificationFailure.TooManySigners to "TooManySigners",
                VerificationFailure.Malformed to "Malformed",
                VerificationFailure.SignatureRefused(CmsFailure.DigestMismatch) to
                    "SignatureRefused(reason=DigestMismatch)",
                VerificationFailure.Tampered to "Tampered",
                VerificationFailure.UnknownEntry(ENTRY) to "UnknownEntry(entry=$ENTRY)",
                VerificationFailure.MissingEntry(ENTRY) to "MissingEntry(entry=$ENTRY)",
                VerificationFailure.PartiallySigned(ENTRY) to "PartiallySigned(entry=$ENTRY)",
                VerificationFailure.MixedSigners to "MixedSigners",
                VerificationFailure.Untrusted(PathFailure.Policy) to "Untrusted(reason=Policy)",
                VerificationFailure.Expired to "Expired",
                VerificationFailure.Revoked to "Revoked",
                VerificationFailure.NotPinned to "NotPinned",
            )
            shown.forEach { (failure, text) -> failure.toString() shouldBe text }
            val anonymous = object : Throwable() {}
            VerificationFailure.Faulted(anonymous::class).toString() shouldBe "Faulted(cause=Throwable)"
        }
    }

    context("a verification and the identity of a signer") {
        test("are equal by their values and show nothing but names and counts") {
            val archives = TestArchives.create()
            val unsigned = archives.archive(MANIFEST, CLASSES)
            val bytes = archives.sign(archives.sign(unsigned, archives.trusted), archives.untrusted)
            val archive = archiveOf(bytes)
            val verifier = SignedArchiveVerifier(anchorsOf(archives.anchor, strangerOf(archives)), revocation = null)
            val verification = verifier.verify(archive).succeeded()
            val again = verifier.verify(archive).succeeded()
            val signers = verification.signers
            val (first, second) = signers
            checkEquality(first, again.signers.first(), second)
            checkEquality(
                verification,
                again,
                Verification(digest = archive.digest, signers = listOf(first), verifier = SIGNED, isVerified = true),
                Verification(digest = archive.digest, signers = signers, verifier = "pinned", isVerified = true),
                Verification(digest = archive.digest, signers = signers, verifier = SIGNED, isVerified = false),
                Verification(digest = DIGEST, signers = signers, verifier = SIGNED, isVerified = true),
            )
            verification.toString() shouldBe
                "Verification(digest=${archive.digest}, verifier=signed, signers=2, isVerified=true)"
            first.toString() shouldBe "SignerIdentity(subject=${first.subject}, issuer=${first.issuer}, " +
                "serial=${first.serial}, fingerprint=${Hex.encode(first.fingerprint)})"
            isSafeToShow(first.toString()) shouldBe true
        }
    }
})
