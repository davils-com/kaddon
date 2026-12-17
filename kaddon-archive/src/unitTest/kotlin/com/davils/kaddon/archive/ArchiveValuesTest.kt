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

import com.davils.kaddon.archive.fixture.checkEquality
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.manifest.codec.JsonManifestCodec
import com.davils.kaddon.manifest.codec.ManifestFailure
import com.davils.kore.core.outcome.failureOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString

private const val ENTRY: String = "\"com/A.class\""
private const val OTHER: String = "\"com/B.class\""
private const val SIGNED: String = "signed"
private const val DEVELOPMENT: String = "development"

private val DIGEST: ArchiveDigest = ArchiveDigest.of(ByteString(ByteArray(ArchiveDigest.SIZE)))
private val OTHER_DIGEST: ArchiveDigest = ArchiveDigest.of(ByteString(ByteArray(ArchiveDigest.SIZE) { 1 }))
private val MALFORMED: ManifestFailure = failureOf("{")
private val WRONG: ManifestFailure = failureOf("[]")

private fun failureOf(text: String): ManifestFailure {
    val decoded = JsonManifestCodec().decode(text.encodeToByteString())
    return checkNotNull(decoded.failureOrNull()) { "The manifest is refused" }
}

class ArchiveValuesTest : FunSpec({
    context("the failures of reading") {
        test("are equal by their values and show them") {
            checkEquality(
                ArchiveFailure.Unreadable(SourceFailure.Missing),
                ArchiveFailure.Unreadable(SourceFailure.Missing),
                ArchiveFailure.Unreadable(SourceFailure.Unavailable),
            )
            checkEquality(
                ArchiveFailure.Faulted(IllegalStateException::class),
                ArchiveFailure.Faulted(IllegalStateException::class),
                ArchiveFailure.Faulted(IllegalArgumentException::class),
            )
            checkEquality(
                ArchiveFailure.OverLimit(LimitKind.Depth, ENTRY),
                ArchiveFailure.OverLimit(LimitKind.Depth, ENTRY),
                ArchiveFailure.OverLimit(LimitKind.Depth, OTHER),
                ArchiveFailure.OverLimit(LimitKind.NameLength, ENTRY),
            )
            checkEquality(
                ArchiveFailure.InvalidName(ENTRY, NameProblem.Empty),
                ArchiveFailure.InvalidName(ENTRY, NameProblem.Empty),
                ArchiveFailure.InvalidName(OTHER, NameProblem.Empty),
                ArchiveFailure.InvalidName(ENTRY, NameProblem.Absolute),
            )
            checkEquality(
                ArchiveFailure.Duplicate(ENTRY),
                ArchiveFailure.Duplicate(ENTRY),
                ArchiveFailure.Duplicate(OTHER),
            )
            checkEquality(
                ArchiveFailure.Collision(ENTRY),
                ArchiveFailure.Collision(ENTRY),
                ArchiveFailure.Collision(OTHER),
            )
            checkEquality(
                ArchiveFailure.Nested(ENTRY),
                ArchiveFailure.Nested(ENTRY),
                ArchiveFailure.Nested(OTHER),
            )
            checkEquality(
                ArchiveFailure.InvalidManifest(MALFORMED),
                ArchiveFailure.InvalidManifest(MALFORMED),
                ArchiveFailure.InvalidManifest(WRONG),
            )
            val shown = listOf(
                ArchiveFailure.Unreadable(SourceFailure.Missing) to "Unreadable(failure=Missing)",
                ArchiveFailure.OverLimit(LimitKind.Depth, ENTRY) to "OverLimit(limit=Depth, entry=$ENTRY)",
                ArchiveFailure.Malformed to "Malformed",
                ArchiveFailure.Encrypted to "Encrypted",
                ArchiveFailure.InvalidName(ENTRY, NameProblem.Empty) to "InvalidName(entry=$ENTRY, problem=Empty)",
                ArchiveFailure.Duplicate(ENTRY) to "Duplicate(entry=$ENTRY)",
                ArchiveFailure.Collision(ENTRY) to "Collision(entry=$ENTRY)",
                ArchiveFailure.Nested(ENTRY) to "Nested(entry=$ENTRY)",
                ArchiveFailure.MissingManifest to "MissingManifest",
                ArchiveFailure.InvalidManifest(MALFORMED) to "InvalidManifest(failure=$MALFORMED)",
            )
            shown.forEach { (failure, text) -> failure.toString() shouldBe text }
        }
    }

    context("the events of archives") {
        test("are equal by their values and show them") {
            checkEquality(
                ArchiveEvent.Read(DIGEST, entries = 1),
                ArchiveEvent.Read(DIGEST, entries = 1),
                ArchiveEvent.Read(OTHER_DIGEST, entries = 1),
                ArchiveEvent.Read(DIGEST, entries = 2),
            )
            checkEquality(
                ArchiveEvent.Refused(DIGEST, ArchiveFailure.Malformed),
                ArchiveEvent.Refused(DIGEST, ArchiveFailure.Malformed),
                ArchiveEvent.Refused(digest = null, failure = ArchiveFailure.Malformed),
                ArchiveEvent.Refused(DIGEST, ArchiveFailure.Encrypted),
            )
            checkEquality(
                ArchiveEvent.Verified(digest = DIGEST, verifier = SIGNED, signers = 1, isVerified = true),
                ArchiveEvent.Verified(digest = DIGEST, verifier = SIGNED, signers = 1, isVerified = true),
                ArchiveEvent.Verified(digest = DIGEST, verifier = "pinned", signers = 1, isVerified = true),
                ArchiveEvent.Verified(digest = DIGEST, verifier = SIGNED, signers = 2, isVerified = true),
                ArchiveEvent.Verified(digest = DIGEST, verifier = SIGNED, signers = 1, isVerified = false),
                ArchiveEvent.Verified(digest = OTHER_DIGEST, verifier = SIGNED, signers = 1, isVerified = true),
            )
            checkEquality(
                ArchiveEvent.Rejected(DIGEST, VerificationFailure.Unsigned),
                ArchiveEvent.Rejected(DIGEST, VerificationFailure.Unsigned),
                ArchiveEvent.Rejected(OTHER_DIGEST, VerificationFailure.Unsigned),
                ArchiveEvent.Rejected(DIGEST, VerificationFailure.Expired),
            )
            checkEquality(
                ArchiveEvent.VerificationDisabled(DIGEST, DEVELOPMENT),
                ArchiveEvent.VerificationDisabled(DIGEST, DEVELOPMENT),
                ArchiveEvent.VerificationDisabled(OTHER_DIGEST, DEVELOPMENT),
                ArchiveEvent.VerificationDisabled(DIGEST, "tests"),
            )
            ArchiveEvent.Read(DIGEST, entries = 1).toString() shouldBe "Read(digest=$DIGEST, entries=1)"
            ArchiveEvent.Refused(DIGEST, ArchiveFailure.Malformed).toString() shouldBe
                "Refused(digest=$DIGEST, failure=Malformed)"
            val verified = ArchiveEvent.Verified(digest = DIGEST, verifier = SIGNED, signers = 1, isVerified = true)
            verified.toString() shouldBe "Verified(digest=$DIGEST, verifier=signed, signers=1, isVerified=true)"
            ArchiveEvent.Rejected(DIGEST, VerificationFailure.Unsigned).toString() shouldBe
                "Rejected(digest=$DIGEST, failure=Unsigned)"
            ArchiveEvent.TOPIC.name.toString() shouldBe "kaddon.archive"
        }
    }
})
