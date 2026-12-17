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
import com.davils.kaddon.archive.internal.outcomeOf
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.outcome.Outcome

/**
 * Accepts an archive whose digest is in [allowlist], whoever signed it, such as an archive the application built
 * itself or reviewed byte by byte. Combine it with a [SignedArchiveVerifier] through [ArchiveVerifiers.allOf] to
 * demand both.
 *
 * Thread-safe if [allowlist] is.
 *
 * @param allowlist the pinned digests, code of the application; one that throws fails the verification with
 *   [VerificationFailure.Faulted].
 * @constructor Pins the digests of [allowlist].
 * @since 1.0.0
 */
public class DigestPinning(private val allowlist: DigestAllowlist) : ArchiveVerifier {
    /**
     * Accepts [archive] if its digest is pinned.
     *
     * @param archive the archive.
     * @return a verification named `pinned` without signers, or [VerificationFailure.NotPinned] or
     *   [VerificationFailure.Faulted].
     * @since 1.0.0
     */
    override suspend fun verify(archive: Archive): Outcome<Verification, VerificationFailure> {
        val asked = attempted { allowlist.contains(archive.digest) }
        val isPinned = asked.getOrElse { cause -> return Outcome.Failure(VerificationFailure.Faulted(cause::class)) }
        val verification = Verification(
            digest = archive.digest,
            signers = emptyList(),
            verifier = NAME,
            isVerified = true,
        )
        return outcomeOf(verification, VerificationFailure.NotPinned.takeUnless { isPinned })
    }

    /**
     * Shows the verifier.
     *
     * @return `DigestPinning`.
     * @since 1.0.0
     */
    override fun toString(): String = "DigestPinning"

    private companion object {
        private const val NAME: String = "pinned"
    }
}
