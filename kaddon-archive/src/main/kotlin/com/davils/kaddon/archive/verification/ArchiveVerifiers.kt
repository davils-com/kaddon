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

package com.davils.kaddon.archive.verification

import com.davils.kaddon.archive.Limits
import com.davils.kaddon.archive.internal.AllOf
import com.davils.kaddon.archive.internal.AnyOf
import com.davils.kaddon.archive.internal.Unverified
import com.davils.kaddon.archive.internal.isShownAsIs
import com.davils.konfetti.core.EventBus
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.kheck.Logger

/**
 * Combines verifiers, and skips verification where the application decides to.
 *
 * @since 1.0.0
 */
public object ArchiveVerifiers {
    /**
     * Returns a verifier that accepts an archive only if every one of [verifiers] does, asked in their order; the
     * first refusal is the failure. Its verification names every verifier, holds the signers of all of them and is
     * verified if one of them verified anything.
     *
     * @param verifiers the verifiers, at least one; one that throws fails with [VerificationFailure.Faulted].
     * @return the verifier.
     * @throws IllegalArgumentException if [verifiers] is empty.
     * @since 1.0.0
     */
    public fun allOf(vararg verifiers: ArchiveVerifier): ArchiveVerifier {
        require(verifiers.isNotEmpty()) { "At least one verifier is required" }
        return AllOf(verifiers.toList().immutableList())
    }

    /**
     * Returns a verifier that accepts an archive if one of [verifiers] does, asked in their order; the verification
     * is that of the first that accepts. If none does, it fails with [VerificationFailure.NoneAccepted].
     *
     * An [unverified] verifier among them accepts every archive the verifiers before it refused.
     *
     * @param verifiers the verifiers, at least one; one that throws counts as a refusal with
     *   [VerificationFailure.Faulted].
     * @return the verifier.
     * @throws IllegalArgumentException if [verifiers] is empty.
     * @since 1.0.0
     */
    public fun anyOf(vararg verifiers: ArchiveVerifier): ArchiveVerifier {
        require(verifiers.isNotEmpty()) { "At least one verifier is required" }
        return AnyOf(verifiers.toList().immutableList())
    }

    /**
     * Returns the only verifier that verifies nothing: it accepts every archive, with a verification named
     * `unverified` that is not verified. Use it only where the archives come from a source the application controls
     * completely, such as in development.
     *
     * Every use publishes [com.davils.kaddon.archive.ArchiveEvent.VerificationDisabled] with the digest of the
     * archive and [reason] on [events] and logs a warning to [logger], so a skipped verification never goes unseen.
     *
     * @param reason why verification is skipped, shown in every event and warning: a text of 1 to
     *   [Limits.MAX_REASON_LENGTH] characters that are shown as they are.
     * @param events the event bus the events go to, such as the one of the host.
     * @param logger the logger the warnings go to; [Logger.None] by default.
     * @return the verifier.
     * @throws IllegalArgumentException if [reason] is blank, too long or holds a character that is not shown as it
     *   is.
     * @since 1.0.0
     */
    public fun unverified(reason: String, events: EventBus, logger: Logger = Logger.None): ArchiveVerifier {
        val isShown = reason.isNotBlank() && reason.length <= Limits.MAX_REASON_LENGTH && isShownAsIs(reason)
        require(isShown) { "The reason is a short text of characters that are shown as they are" }
        return Unverified(reason = reason, events = events, logger = logger)
    }
}
