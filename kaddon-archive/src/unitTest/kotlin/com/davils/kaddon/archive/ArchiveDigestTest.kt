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

import com.davils.kaddon.archive.fixture.checkEquality
import com.davils.krypt.core.algorithm.DigestAlgorithm
import com.davils.krypt.primitive.Crypto
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.byteArray
import io.kotest.property.arbitrary.constant
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.io.bytestring.ByteString

private const val HEX_LENGTH: Int = 64
private const val EMPTY_SHA256: String = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

private val ZERO: ArchiveDigest = ArchiveDigest.of(ByteString(ByteArray(ArchiveDigest.SIZE)))

class ArchiveDigestTest : FunSpec({
    context("a digest") {
        test("holds 32 bytes and shows them in hexadecimal") {
            val digest = Crypto().digests.digest(ByteString(), DigestAlgorithm.Sha256)
            val parsed = ArchiveDigest.of(digest)
            parsed.bytes shouldBe digest
            parsed.hex shouldBe EMPTY_SHA256
            parsed.toString() shouldBe "sha256:$EMPTY_SHA256"
            checkEquality(parsed, ArchiveDigest.of(digest), ZERO)
        }

        test("of another size is refused") {
            shouldThrow<IllegalArgumentException> { ArchiveDigest.of(ByteString(ByteArray(ArchiveDigest.SIZE - 1))) }
            shouldThrow<IllegalArgumentException> { ArchiveDigest.of(ByteString(ByteArray(ArchiveDigest.SIZE + 1))) }
        }
    }

    context("parsing a digest") {
        test("reads 64 hexadecimal digits in either case") {
            ArchiveDigest.parseOrNull(EMPTY_SHA256)?.hex shouldBe EMPTY_SHA256
            ArchiveDigest.parseOrNull(EMPTY_SHA256.uppercase())?.hex shouldBe EMPTY_SHA256
        }

        test("refuses every other text") {
            ArchiveDigest.parseOrNull("") shouldBe null
            ArchiveDigest.parseOrNull(EMPTY_SHA256.dropLast(1)) shouldBe null
            ArchiveDigest.parseOrNull(EMPTY_SHA256 + "0") shouldBe null
            ArchiveDigest.parseOrNull("g" + EMPTY_SHA256.drop(1)) shouldBe null
            ArchiveDigest.parseOrNull("sha256:$EMPTY_SHA256") shouldBe null
        }

        test("gives back every digest it showed") {
            checkAll(Arb.byteArray(Arb.constant(ArchiveDigest.SIZE), Arb.byte())) { bytes ->
                val digest = ArchiveDigest.of(ByteString(bytes))
                ArchiveDigest.parseOrNull(digest.hex) shouldBe digest
            }
        }

        test("never throws on hostile text") {
            checkAll(Arb.string(minSize = HEX_LENGTH, maxSize = HEX_LENGTH)) { text ->
                val parsed = ArchiveDigest.parseOrNull(text)
                parsed?.hex shouldBe parsed?.let { text.lowercase() }
            }
        }
    }
})
