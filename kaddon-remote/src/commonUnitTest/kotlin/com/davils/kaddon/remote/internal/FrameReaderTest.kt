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

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.fixture.hex
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.byteArray
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.io.bytestring.ByteString

private const val BYTE_VALUES: Int = 256

private const val MAX_FRAMES: Int = 6
private const val MAX_BODY: Int = 40

private fun chunks(bytes: ByteArray, size: Int): List<ByteString> =
    bytes.asList().chunked(size) { chunk -> ByteString(chunk.toByteArray()) }

class FrameReaderTest : FunSpec({
    context("framing") {
        test("writes the length as four bytes in network order before the body") {
            framed(hex("01 02 03")) shouldBe hex("00 00 00 03 01 02 03")
            framed(ByteString()) shouldBe hex("00 00 00 00")
            framed(filled(BYTE_VALUES)).substring(startIndex = 0, endIndex = HEADER_BYTES) shouldBe hex("00 00 01 00")
        }

        test("reads back every frame however the stream is cut") {
            val bodies = Arb.list(Arb.byteArray(Arb.int(0..MAX_BODY), Arb.byte()), 1..MAX_FRAMES)
            checkAll(bodies, Arb.int(1..MAX_BODY)) { arrays, size ->
                val expected = arrays.map(::ByteString)
                val stream = expected.map(::framed).fold(ByteArray(0)) { all, frame -> all + frame.toByteArray() }
                val reader = FrameReader()
                val read = chunks(stream, size).flatMap { chunk -> checkNotNull(reader.feed(chunk).getOrNull()) }
                read shouldBe expected
            }
        }
    }

    context("the limit of a frame") {
        test("refuses a frame larger than the limit as soon as its length is read") {
            val reader = FrameReader()
            reader.feed(hex("FF FF")) shouldBe Outcome.Success(emptyList())
            reader.feed(hex("FF FF")) shouldBe Outcome.Failure(ProtocolFailure.FrameTooLarge(UInt.MAX_VALUE.toLong()))
        }

        test("accepts a frame of exactly the limit and refuses one byte more") {
            val limit = Limits.MAX_FRAME_BYTES.toLong()
            FrameReader().feed(hex("01 00 00 01")) shouldBe Outcome.Failure(ProtocolFailure.FrameTooLarge(limit + 1))
            FrameReader().feed(hex("01 00 00 00")) shouldBe Outcome.Success(emptyList())
        }
    }
})
