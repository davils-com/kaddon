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
import com.davils.kaddon.archive.ArchiveEvent
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.archive.verification.Verification
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.konfetti.core.EventBus
import com.davils.konfetti.core.publish.Emitter
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.Logger

private const val NAME: String = "unverified"

internal class Unverified(private val reason: String, events: EventBus, logger: Logger) : ArchiveVerifier {
    private val emitter: Emitter<ArchiveEvent> = Emitter(events, ArchiveEvent.TOPIC)
    private val log: ArchiveLog = ArchiveLog(logger)

    override suspend fun verify(archive: Archive): Outcome<Verification, VerificationFailure> {
        val _ = emitter.emit { ArchiveEvent.VerificationDisabled(archive.digest, reason) }
        log.disabled(archive.digest, reason)
        val verification = Verification(
            digest = archive.digest,
            signers = emptyList(),
            verifier = NAME,
            isVerified = false,
        )
        return Outcome.Success(verification)
    }

    override fun toString(): String = "Unverified(reason=${shownReason(reason)})"
}
