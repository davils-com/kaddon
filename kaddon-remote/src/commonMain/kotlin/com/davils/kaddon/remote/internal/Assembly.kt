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

package com.davils.kaddon.remote.internal

import com.davils.kaddon.remote.ArchiveProblem
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.session.ReceivedArchive
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.outcome.Outcome
import com.davils.krypt.core.ConstantTime
import com.davils.krypt.core.algorithm.DigestAlgorithm
import com.davils.krypt.primitive.Crypto
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.append
import kotlinx.io.bytestring.buildByteString

internal class Assembly(private val maxBytes: Int, private val crypto: Crypto) {
    private val parts: MutableList<ByteString> = mutableListOf()
    private var first: Load? = null
    private var size: Long = 0L

    suspend fun add(load: Load): Outcome<ReceivedArchive?, ArchiveProblem> {
        val problem = problemOf(load)
        if (problem != null) return Outcome.Failure(problem)
        first = first ?: load
        parts += load.bytes
        size += load.bytes.size
        return completed(load)
    }

    private fun problemOf(load: Load): ArchiveProblem? {
        val known = first ?: load
        val checks = listOf(
            ArchiveProblem.Duplicate to (load.part < parts.size),
            ArchiveProblem.Gap to (load.part > parts.size),
            ArchiveProblem.TotalChanged to (load.total != known.total),
            ArchiveProblem.DigestChanged to (load.digest != known.digest),
            ArchiveProblem.TooLarge to (size + load.bytes.size > maxBytes),
        )
        return checks.firstOrNull { (_, isBroken) -> isBroken }?.first
    }

    private suspend fun completed(load: Load): Outcome<ReceivedArchive?, ArchiveProblem> {
        if (parts.size < load.total) return Outcome.Success(null)
        return assembled(load.digest)
    }

    private suspend fun assembled(digest: ByteString): Outcome<ReceivedArchive?, ArchiveProblem> {
        val bytes = buildByteString(size.toInt()) { parts.forEach { part -> append(part) } }
        parts.clear()
        val computed = attempted { crypto.digests.digest(data = bytes, algorithm = DigestAlgorithm.Sha256) }
        val isMatching = ConstantTime.equals(first = digest, second = computed.getOrDefault(ByteString()))
        if (!isMatching) return Outcome.Failure(ArchiveProblem.DigestMismatch)
        return Outcome.Success(ReceivedArchive(bytes = bytes, digest = digest))
    }
}
