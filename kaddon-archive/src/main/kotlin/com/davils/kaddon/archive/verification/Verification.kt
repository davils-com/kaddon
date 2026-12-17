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

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

/**
 * What a verifier found when it accepted an archive. Only the verifiers of Kaddon create one.
 *
 * Immutable and thread-safe.
 *
 * @property digest the digest of the archive.
 * @property verifier the name of the verifier, such as `signed`, `pinned`, `unverified` or `allOf(signed, pinned)`.
 * @property isVerified `false` only if no verifier but [ArchiveVerifiers.unverified] took part.
 * @since 1.0.0
 */
public class Verification internal constructor(
    public val digest: ArchiveDigest,
    signers: List<SignerIdentity>,
    public val verifier: String,
    public val isVerified: Boolean,
) {
    /**
     * The signers whose signatures cover every entry, ordered by their fingerprint; empty if no verifier checked
     * signatures.
     *
     * @since 1.0.0
     */
    public val signers: List<SignerIdentity> = signers.immutableList()

    private val values: List<Any> get() = listOf(digest, signers, verifier, isVerified)

    /**
     * Compares the digest, the signers, the verifier and whether the archive was verified.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same verification.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Verification && other.values == values

    /**
     * Hashes the digest, the signers, the verifier and whether the archive was verified.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = values.hashCode()

    /**
     * Shows the digest, the verifier, the number of signers and whether the archive was verified.
     *
     * @return the verification as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "Verification(digest=$digest, verifier=$verifier, signers=${signers.size}, isVerified=$isVerified)"
}
