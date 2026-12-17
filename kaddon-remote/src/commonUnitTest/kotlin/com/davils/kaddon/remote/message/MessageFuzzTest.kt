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

package com.davils.kaddon.remote.message

import com.davils.kaddon.remote.fixture.Mutation
import com.davils.kaddon.remote.fixture.messageArb
import com.davils.kore.core.outcome.Outcome
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.byteArray
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.io.bytestring.ByteString

private const val RANDOM_FRAMES: Int = 2_000
private const val MUTATED_FRAMES: Int = 2_000
private const val MAX_RANDOM_BYTES: Int = 64
private const val MAX_POSITION: Int = 1_024

private fun accepted(frame: ByteString): Boolean {
    val decoded = MessageCodec.decode(frame)
    val isCanonical = decoded !is Outcome.Success || MessageCodec.encode(decoded.value) == frame
    isCanonical shouldBe true
    return decoded is Outcome.Success
}

private fun mutated(frame: ByteArray, position: Int, value: Byte, mutation: Mutation): ByteArray {
    val at = position % (frame.size + 1)
    val head = frame.copyOfRange(fromIndex = 0, toIndex = at)
    return when (mutation) {
        Mutation.Replace -> frame.copyOf().also { copy -> copy[at % frame.size] = value }
        Mutation.Truncate -> head
        Mutation.Insert -> head + value + frame.copyOfRange(fromIndex = at, toIndex = frame.size)
    }
}

class MessageFuzzTest : FunSpec({
    context("decoding hostile bytes") {
        test("answers random bytes with an outcome and never throws") {
            checkAll(RANDOM_FRAMES, Arb.byteArray(Arb.int(0..MAX_RANDOM_BYTES), Arb.byte())) { bytes ->
                accepted(ByteString(bytes))
            }
        }

        test("accepts a mutated frame only when it is the canonical encoding of a message") {
            val change = Arb.bind(Arb.int(0..MAX_POSITION), Arb.byte(), Arb.enum<Mutation>()) { at, value, mutation ->
                Triple(at, value, mutation)
            }
            checkAll(MUTATED_FRAMES, messageArb, change) { message, (at, value, mutation) ->
                val frame = MessageCodec.encode(message).toByteArray()
                accepted(ByteString(mutated(frame = frame, position = at, value = value, mutation = mutation)))
            }
        }
    }
})
