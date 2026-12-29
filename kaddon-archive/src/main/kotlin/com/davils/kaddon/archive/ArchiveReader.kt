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

import com.davils.kaddon.archive.internal.ArchiveLog
import com.davils.kaddon.archive.internal.ArchiveReading
import com.davils.kaddon.archive.internal.isManifestName
import com.davils.kaddon.archive.internal.verifiedBy
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.archive.verification.Verification
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.manifest.codec.ManifestCodec
import com.davils.konfetti.core.EventBus
import com.davils.konfetti.core.publish.Emitter
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.kheck.Logger
import com.davils.krypt.primitive.Crypto

/**
 * Reads addon archives in memory within [limits] and verifies them, made by [archiveReader].
 *
 * [read] takes the bytes from an [ArchiveSource] and parses them once, front to back, with a `ZipInputStream` over
 * the bytes in memory: it counts every byte while it inflates and never trusts the sizes an entry declares, and it
 * stops at the first limit an archive breaks. It refuses an encrypted entry, a name that is no safe relative path, a
 * name that repeats or that collides with another once case and Unicode normalization are folded, a nested archive, a
 * directory with content and an archive without a valid manifest of its addon. [verify] runs an [ArchiveVerifier]
 * on an archive that was read. Neither ever throws: every refusal is a typed failure, and code of the application,
 * such as the source, the codec or a verifier, is contained.
 *
 * Both publish an [ArchiveEvent] on the event bus and log through the logger of the reader, which name digests,
 * counts and the kind of a failure, never the content of an entry.
 *
 * Thread-safe: a reader keeps no state between calls.
 *
 * @property limits the limits of every archive the reader reads.
 * @property manifest the name of the entry that holds the manifest of the addon.
 * @property codec the codec of the manifest of the addon.
 * @since 1.0.0
 */
public class ArchiveReader internal constructor(
    public val limits: ArchiveLimits,
    public val manifest: String,
    public val codec: ManifestCodec,
    crypto: Crypto,
    events: EventBus?,
    logger: Logger,
) : Validatable {
    private val reading: ArchiveReading = ArchiveReading(
        limits = limits,
        manifest = manifest,
        codec = codec,
        crypto = crypto,
    )
    private val emitter: Emitter<ArchiveEvent> = Emitter(events, ArchiveEvent.TOPIC)
    private val log: ArchiveLog = ArchiveLog(logger)

    /**
     * Reads the archive of [source] within [limits].
     *
     * @param source where the bytes come from; it is asked for at most [ArchiveLimits.archiveBytes] bytes.
     * @return the archive, or why it was refused.
     * @since 1.0.0
     */
    public suspend fun read(source: ArchiveSource): Outcome<Archive, ArchiveFailure> {
        val result = reading.read(source)
        when (val outcome = result.outcome) {
            is Outcome.Success -> {
                val archive = outcome.value
                val _ = emitter.emit { ArchiveEvent.Read(archive.digest, archive.entries.size) }
                log.read(archive.digest, archive.entries.size)
            }

            is Outcome.Failure -> {
                val _ = emitter.emit { ArchiveEvent.Refused(result.digest, outcome.failure) }
                log.refused(result.digest, outcome.failure)
            }
        }
        return result.outcome
    }

    /**
     * Verifies [archive] with [verifier].
     *
     * @param archive an archive this or another reader read.
     * @param verifier the verifier; one that throws fails with [VerificationFailure.Faulted].
     * @return what the verifier found, or why it refused the archive.
     * @since 1.0.0
     */
    public suspend fun verify(archive: Archive, verifier: ArchiveVerifier): Outcome<Verification, VerificationFailure> {
        val outcome = verifiedBy(verifier, archive)
        when (outcome) {
            is Outcome.Success -> {
                val verification = outcome.value
                val signers = verification.signers.size
                val _ = emitter.emit {
                    ArchiveEvent.Verified(
                        digest = archive.digest,
                        verifier = verification.verifier,
                        signers = signers,
                        isVerified = verification.isVerified,
                    )
                }
                log.verified(archive.digest, verification.verifier, signers)
            }

            is Outcome.Failure -> {
                val _ = emitter.emit { ArchiveEvent.Rejected(archive.digest, outcome.failure) }
                log.rejected(archive.digest, outcome.failure)
            }
        }
        return outcome
    }

    override fun ValidationScope.validate() {
        if (isManifestName(manifest)) return
        fail(::manifest, "must name a file that a signature covers", ViolationCodes.INVALID_MANIFEST)
    }

    /**
     * Shows the limits.
     *
     * @return the reader as text.
     * @since 1.0.0
     */
    override fun toString(): String = "ArchiveReader($limits)"
}
