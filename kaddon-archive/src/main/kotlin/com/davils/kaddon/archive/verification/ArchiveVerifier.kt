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
import com.davils.kore.core.outcome.Outcome

/**
 * Decides whether an archive may be loaded. Verification fails closed: Kaddon has no verifier that accepts every
 * archive, and [ArchiveVerifiers.unverified] is the only way around verification.
 *
 * Only the verifiers of Kaddon create a [Verification]: [SignedArchiveVerifier], [DigestPinning] and those of
 * [ArchiveVerifiers]. A verifier of the application can therefore narrow what one of them accepts, by refusing more,
 * but never accept an archive none of them accepted.
 *
 * @since 1.0.0
 */
public interface ArchiveVerifier {
    /**
     * Verifies [archive].
     *
     * @param archive the archive, as an [com.davils.kaddon.archive.ArchiveReader] read it.
     * @return what was verified, or why the archive was refused.
     * @since 1.0.0
     */
    public suspend fun verify(archive: Archive): Outcome<Verification, VerificationFailure>
}
