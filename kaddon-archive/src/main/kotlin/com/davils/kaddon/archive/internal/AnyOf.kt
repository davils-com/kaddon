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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.archive.internal

import com.davils.kaddon.archive.Archive
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.archive.verification.Verification
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.outcome.Outcome

internal class AnyOf(private val verifiers: List<ArchiveVerifier>) : ArchiveVerifier {
    override suspend fun verify(archive: Archive): Outcome<Verification, VerificationFailure> {
        val failures = mutableListOf<VerificationFailure>()
        verifiers.forEach { verifier ->
            when (val outcome = verifiedBy(verifier, archive)) {
                is Outcome.Success -> return outcome
                is Outcome.Failure -> failures += outcome.failure
            }
        }
        return Outcome.Failure(VerificationFailure.NoneAccepted(failures.immutableList()))
    }

    override fun toString(): String = "AnyOf(${verifiers.size} verifiers)"
}
