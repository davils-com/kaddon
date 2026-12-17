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

package com.davils.kaddon.archive.internal

import com.davils.kaddon.archive.Archive
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.archive.verification.Verification
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrElse

internal class AllOf(private val verifiers: List<ArchiveVerifier>) : ArchiveVerifier {
    override suspend fun verify(archive: Archive): Outcome<Verification, VerificationFailure> {
        val verifications = verifiers.map { verifier ->
            verifiedBy(verifier, archive).getOrElse { failure -> return Outcome.Failure(failure) }
        }
        val signers = verifications.flatMap { verification -> verification.signers }
        val names = verifications.joinToString { verification -> verification.verifier }
        val verification = Verification(
            digest = archive.digest,
            signers = ordered(signers),
            verifier = "allOf($names)",
            isVerified = verifications.any { found -> found.isVerified },
        )
        return Outcome.Success(verification)
    }

    override fun toString(): String = "AllOf(${verifiers.size} verifiers)"
}
