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

package com.davils.kaddon.remote.channel

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.fixture.channelArb
import com.davils.kaddon.remote.fixture.checkEquality
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.fixture.hex
import com.davils.kaddon.remote.fixture.textArb
import com.davils.kore.core.outcome.Outcome
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.byteArray
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString

private const val BYTES_PER_UNIT: Int = 3

private const val SHORT: Int = 4
private const val MAX_FUZZ_BYTES: Int = 64

private val invoices: ChannelName = ChannelName("billing.invoices")
private val refunds: ChannelName = ChannelName("billing.refunds")

class ChannelsTest : FunSpec({
    context("the name of a channel") {
        test("accepts lower-case segments separated by dots") {
            checkAll(channelArb) { name -> ChannelName.parseOrNull(name.value) shouldBe name }
            invoices.toString() shouldBe "billing.invoices"
        }

        test("refuses a name that breaks the rule") {
            listOf(
                "",
                "Billing",
                "billing..invoices",
                ".billing",
                "billing.",
                "a b",
                "a".repeat(Limits.MAX_CHANNEL_LENGTH + 1),
            ).forEach { text ->
                ChannelName.parseOrNull(text) shouldBe null
                shouldThrow<IllegalArgumentException> { ChannelName(text) }
            }
        }
    }

    context("the codec of bytes") {
        test("hands every payload through unchanged") {
            checkAll(Arb.byteArray(Arb.int(0..MAX_FUZZ_BYTES), Arb.byte())) { array ->
                val bytes = ByteString(array)
                RemoteCodecs.bytes.decode(RemoteCodecs.bytes.encode(bytes)) shouldBe Outcome.Success(bytes)
            }
            RemoteCodecs.bytes.toString() shouldBe "RemoteCodecs.bytes"
            RemoteCodecs.bytes.decode(filled(Limits.MAX_PAYLOAD_BYTES + 1)) shouldBe Outcome.Failure(
                CodecFailure.TooLarge,
            )
        }
    }

    context("the codec of text") {
        test("reads back every text it writes") {
            val codec = RemoteCodecs.text()
            checkAll(textArb) { text -> codec.decode(codec.encode(text)) shouldBe Outcome.Success(text) }
        }

        test("refuses bytes that are no UTF-8") {
            val codec = RemoteCodecs.text()
            codec.decode(hex("C3 28")) shouldBe Outcome.Failure(CodecFailure.Malformed)
            codec.decode(hex("C0 AF")) shouldBe Outcome.Failure(CodecFailure.Malformed)
            codec.decode(hex("ED A0 80")) shouldBe Outcome.Failure(CodecFailure.Malformed)
            codec.decode(hex("FF")) shouldBe Outcome.Failure(CodecFailure.Malformed)
        }

        test("never throws on hostile bytes") {
            val codec = RemoteCodecs.text(maxLength = SHORT)
            checkAll(Arb.byteArray(Arb.int(0..MAX_FUZZ_BYTES), Arb.byte())) { array ->
                val decoded = codec.decode(ByteString(array))
                val isBounded = decoded !is Outcome.Success || decoded.value.length <= SHORT
                isBounded shouldBe true
            }
        }

        test("refuses text beyond its longest length, before it decodes when the bytes alone are too many") {
            val codec = RemoteCodecs.text(maxLength = SHORT)
            codec.decode("abcd".encodeToByteString()) shouldBe Outcome.Success("abcd")
            codec.decode("abcde".encodeToByteString()) shouldBe Outcome.Failure(CodecFailure.TooLarge)
            codec.decode(filled(SHORT * BYTES_PER_UNIT + 1)) shouldBe Outcome.Failure(CodecFailure.TooLarge)
            shouldThrow<IllegalArgumentException> { codec.encode("abcde") }
            shouldThrow<IllegalArgumentException> { codec.encode("\uDC00") }
        }

        test("takes a longest length within the limit") {
            shouldThrow<IllegalArgumentException> { RemoteCodecs.text(maxLength = -1) }
            shouldThrow<IllegalArgumentException> { RemoteCodecs.text(maxLength = Limits.MAX_TEXT_LENGTH + 1) }
            RemoteCodecs.text(maxLength = 0).decode(ByteString()) shouldBe Outcome.Success("")
        }

        test("compares by its longest length") {
            checkEquality(RemoteCodecs.text(SHORT), RemoteCodecs.text(SHORT), RemoteCodecs.text(SHORT + 1))
            RemoteCodecs.text(SHORT).toString() shouldBe "RemoteCodecs.text(maxLength=4)"
        }
    }

    context("a channel") {
        test("compares by its name and its codecs and shows its name") {
            val text = RemoteCodecs.text()
            checkEquality(
                RemoteChannel(invoices, text, RemoteCodecs.bytes),
                RemoteChannel(invoices, text, RemoteCodecs.bytes),
                RemoteChannel(refunds, text, RemoteCodecs.bytes),
                RemoteChannel(invoices, RemoteCodecs.bytes, RemoteCodecs.bytes),
                RemoteChannel(invoices, text, text),
            )
            checkEquality(
                NotificationChannel(invoices, text),
                NotificationChannel(invoices, text),
                NotificationChannel(refunds, text),
                NotificationChannel(invoices, RemoteCodecs.bytes),
            )
            RemoteChannel(invoices, text, text).toString() shouldBe "RemoteChannel(billing.invoices)"
            NotificationChannel(invoices, text).toString() shouldBe "NotificationChannel(billing.invoices)"
        }
    }
})
