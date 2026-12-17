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
import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.session.ReceivedArchive
import com.davils.kore.core.outcome.Outcome
import com.davils.krypt.core.algorithm.DigestAlgorithm
import com.davils.krypt.primitive.Crypto
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.io.bytestring.ByteString

private const val PART: Int = 4
private const val MAX_BYTES: Int = 12

private val crypto: Crypto = Crypto()
private val archive: ByteString = ByteString(ByteArray(10) { index -> index.toByte() })

private suspend fun digestOf(bytes: ByteString): ByteString =
    crypto.digests.digest(data = bytes, algorithm = DigestAlgorithm.Sha256)

private fun partsOf(bytes: ByteString, digest: ByteString, total: Int = 3): List<Load> = (0..<total).map { part ->
    val from = minOf(a = part * PART, b = bytes.size - 1)
    val until = minOf(a = from + PART, b = bytes.size)
    Load(part = part, total = total, digest = digest, bytes = bytes.substring(startIndex = from, endIndex = until))
}

private suspend fun outcomesOf(loads: List<Load>): List<Outcome<ReceivedArchive?, ArchiveProblem>> {
    val assembly = Assembly(maxBytes = MAX_BYTES, crypto = crypto)
    return loads.map { load -> assembly.add(load) }
}

class AssemblyTest : FunSpec({
    context("the parts of an archive") {
        test("assemble in order into the archive once the digest matches") {
            val digest = digestOf(archive)
            val outcomes = outcomesOf(partsOf(bytes = archive, digest = digest))
            outcomes.take(2) shouldBe listOf(Outcome.Success(null), Outcome.Success(null))
            val received = outcomes.last().shouldBeInstanceOf<Outcome.Success<ReceivedArchive?>>().value
            received shouldBe ReceivedArchive(bytes = archive, digest = digest)
        }

        test("refuse a gap, a duplicate and a part out of order") {
            val parts = partsOf(bytes = archive, digest = digestOf(archive))
            outcomesOf(listOf(parts[0], parts[2])).last() shouldBe Outcome.Failure(ArchiveProblem.Gap)
            outcomesOf(listOf(parts[1])).last() shouldBe Outcome.Failure(ArchiveProblem.Gap)
            outcomesOf(listOf(parts[0], parts[0])).last() shouldBe Outcome.Failure(ArchiveProblem.Duplicate)
        }

        test("refuse a part that changes the total or the digest") {
            val digest = digestOf(archive)
            val parts = partsOf(bytes = archive, digest = digest)
            val longer = partsOf(bytes = archive, digest = digest, total = 4)
            val other = partsOf(bytes = archive, digest = filled(Limits.DIGEST_BYTES))
            outcomesOf(listOf(parts[0], longer[1])).last() shouldBe Outcome.Failure(ArchiveProblem.TotalChanged)
            outcomesOf(listOf(parts[0], other[1])).last() shouldBe Outcome.Failure(ArchiveProblem.DigestChanged)
        }

        test("refuse an archive beyond its largest size before the last part") {
            val large = filled(MAX_BYTES + 4)
            val parts = partsOf(bytes = large, digest = digestOf(large), total = 4)
            outcomesOf(parts).last() shouldBe Outcome.Failure(ArchiveProblem.TooLarge)
        }

        test("refuse an archive whose digest does not match") {
            val parts = partsOf(bytes = archive, digest = filled(Limits.DIGEST_BYTES))
            outcomesOf(parts).last() shouldBe Outcome.Failure(ArchiveProblem.DigestMismatch)
        }
    }
})
