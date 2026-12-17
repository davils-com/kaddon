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
import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.archive.ArchiveFailure
import com.davils.kaddon.archive.ArchiveLimits
import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.LimitKind
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.manifest.codec.ManifestCodec
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.getOrElse
import com.davils.kore.core.outcome.map
import com.davils.kore.core.outcome.mapFailure
import com.davils.krypt.core.algorithm.DigestAlgorithm
import com.davils.krypt.primitive.Crypto
import kotlinx.io.bytestring.ByteString

internal class ArchiveReading(
    private val limits: ArchiveLimits,
    private val codec: ManifestCodec,
    private val crypto: Crypto,
) {
    suspend fun read(source: ArchiveSource): ReadResult {
        val fetched = fetched(source)
        val bytes = fetched.getOrElse { failure ->
            return ReadResult(digest = null, outcome = Outcome.Failure(failure))
        }
        val digest = ArchiveDigest.of(crypto.digests.digest(bytes, DigestAlgorithm.Sha256))
        return ReadResult(digest = digest, outcome = archiveOf(bytes, digest))
    }

    private suspend fun fetched(source: ArchiveSource): Outcome<ByteString, ArchiveFailure> {
        val attempt = attempted { source.read(limits.archiveBytes) }
        val outcome = attempt.getOrElse { cause -> return Outcome.Failure(ArchiveFailure.Faulted(cause::class)) }
        val read = outcome.mapFailure(ArchiveFailure::Unreadable)
        return read.flatMap(::bounded)
    }

    private fun bounded(bytes: ByteString): Outcome<ByteString, ArchiveFailure> {
        val isTooLarge = bytes.size > limits.archiveBytes
        val failure = ArchiveFailure.OverLimit(LimitKind.ArchiveBytes, entry = null).takeIf { isTooLarge }
        return outcomeOf(bytes, failure)
    }

    private fun archiveOf(bytes: ByteString, digest: ArchiveDigest): Outcome<Archive, ArchiveFailure> {
        val parsed = isolated { EntryReading(bytes.toByteArray(), limits).read() }
        val entries = parsed.getOrElse { cause -> return Outcome.Failure(failureOf(cause)) }
        val manifest = manifestOf(entries)
        return manifest.map { found -> Archive(bytes = bytes, digest = digest, entries = entries, manifest = found) }
    }

    private fun manifestOf(entries: Map<String, ByteString>): Outcome<AddonManifest, ArchiveFailure> {
        val encoded = entries[Manifests.PATH] ?: return Outcome.Failure(ArchiveFailure.MissingManifest)
        return decoded(encoded)
    }

    private fun decoded(encoded: ByteString): Outcome<AddonManifest, ArchiveFailure> {
        val attempt = isolated { codec.decode(encoded) }
        val decoded = attempt.getOrElse { cause -> return Outcome.Failure(ArchiveFailure.Faulted(cause::class)) }
        return decoded.mapFailure(ArchiveFailure::InvalidManifest)
    }

    private companion object {
        private fun failureOf(cause: Throwable): ArchiveFailure {
            val refusal = cause as? Refusal ?: return ArchiveFailure.Malformed
            return refusal.failure
        }
    }
}
