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

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.MalformedReason
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.fixture.bytes
import com.davils.kaddon.remote.fixture.bytesOf
import com.davils.kaddon.remote.fixture.frameOf
import com.davils.kaddon.remote.fixture.hex
import com.davils.kaddon.remote.fixture.messageArb
import com.davils.kaddon.remote.fixture.number
import com.davils.kaddon.remote.fixture.text
import com.davils.kaddon.remote.fixture.textMap
import com.davils.kaddon.remote.internal.LEVEL_IDS
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import com.davils.krypt.cose.cbor.CborItem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.checkAll
import kotlinx.io.bytestring.ByteString

private const val HELLO_TOKEN: String = "Hello.token"
private const val HEALTH_ID: String = "Health.id"
private const val SETTINGS_VALUES: String = "Settings.values"
private const val READY_VERSION: String = "Ready.version"
private const val LOG_LOGGER: String = "Log.logger"

private val INFO: CborItem = number(LEVEL_IDS.getValue(LogLevel.Info).toLong())

private fun malformed(reason: MalformedReason, at: String = ""): Outcome<Message, ProtocolFailure> =
    Outcome.Failure(ProtocolFailure.Malformed(reason, at))

private fun decoded(text: String): Outcome<Message, ProtocolFailure> = MessageCodec.decode(hex(text))

class MessageCodecTest : FunSpec({
    context("encoding and decoding") {
        test("reads back every message it writes") {
            checkAll(messageArb) { message ->
                MessageCodec.decode(MessageCodec.encode(message)) shouldBe Outcome.Success(message)
            }
        }

        test("writes every message the same way every time") {
            checkAll(messageArb) { message ->
                MessageCodec.encode(message) shouldBe MessageCodec.encode(message)
            }
        }

        test("writes a map of integer keys with the type under key 0 and the fields from key 1") {
            MessageCodec.encode(Start) shouldBe hex("A1 00 05")
            MessageCodec.encode(Bye(ByeReason.Violation)) shouldBe hex("A2 00 10 01 04")
            MessageCodec.encode(Hello(protocol = 1, token = bytesOf(1, 2))) shouldBe hex("A3 00 01 01 01 02 42 01 02")
            MessageCodec.encode(Fault(id = 7, code = FaultCode.Busy)) shouldBe hex("A3 00 0D 01 07 02 05")
        }
    }

    context("the structure of a message") {
        test("refuses a frame that is no map") {
            decoded("01") shouldBe malformed(MalformedReason.WrongType)
        }

        test("refuses a map without a type") {
            decoded("A1 01 01") shouldBe malformed(MalformedReason.MissingKey)
        }

        test("refuses a type that is no unsigned integer") {
            decoded("A1 00 61 61") shouldBe malformed(MalformedReason.WrongType)
            decoded("A1 00 20") shouldBe malformed(MalformedReason.UnknownType)
        }

        test("refuses a type it does not know") {
            decoded("A1 00 18 63") shouldBe malformed(MalformedReason.UnknownType)
            decoded("A1 00 00") shouldBe malformed(MalformedReason.UnknownType)
            decoded("A1 00 1B FF FF FF FF FF FF FF FF") shouldBe malformed(MalformedReason.UnknownType)
        }

        test("refuses a key it does not know") {
            decoded("A2 00 05 01 01") shouldBe malformed(MalformedReason.UnknownKey, "Start.1")
            decoded("A2 00 05 61 61 01") shouldBe malformed(MalformedReason.UnknownKey, "Start")
            decoded("A3 00 09 01 01 03 01") shouldBe malformed(MalformedReason.UnknownKey, "Health.3")
            decoded("A2 00 05 1B FF FF FF FF FF FF FF FF 01") shouldBe malformed(MalformedReason.UnknownKey, "Start")
        }

        test("refuses a field that is missing") {
            decoded("A2 00 01 01 01") shouldBe malformed(MalformedReason.MissingKey, HELLO_TOKEN)
            decoded("A1 00 10") shouldBe malformed(MalformedReason.MissingKey, "Bye.reason")
        }

        test("refuses a field of the wrong type") {
            decoded("A3 00 01 01 01 02 61 61") shouldBe malformed(MalformedReason.WrongType, HELLO_TOKEN)
            decoded("A2 00 09 01 20") shouldBe malformed(MalformedReason.WrongType, HEALTH_ID)
            decoded("A2 00 09 01 61 61") shouldBe malformed(MalformedReason.WrongType, HEALTH_ID)
            decoded("A2 00 04 01 01") shouldBe malformed(MalformedReason.WrongType, SETTINGS_VALUES)
            decoded("A2 00 04 01 A1 01 01") shouldBe malformed(MalformedReason.WrongType, SETTINGS_VALUES)
            decoded("A2 00 04 01 A1 61 61 01") shouldBe malformed(MalformedReason.WrongType, SETTINGS_VALUES)
            decoded("A3 00 0E 01 01 02 40") shouldBe malformed(MalformedReason.WrongType, "Notify.channel")
        }
    }

    context("the encoding of CBOR") {
        test("refuses duplicate keys") {
            val outcome = decoded("A2 00 05 00 05")
            val isRefused = outcome == malformed(MalformedReason.DuplicateKey) ||
                outcome == malformed(MalformedReason.NotDeterministic)
            isRefused shouldBe true
        }

        test("refuses items of indefinite length") {
            decoded("BF 00 05 FF") shouldBe malformed(MalformedReason.IndefiniteLength)
        }

        test("refuses an encoding that is not deterministic") {
            decoded("A1 00 18 05") shouldBe malformed(MalformedReason.NotDeterministic)
            decoded("A3 00 01 02 42 01 02 01 01") shouldBe malformed(MalformedReason.NotDeterministic)
        }

        test("refuses bytes after the message and a message that ends early") {
            decoded("A1 00 05 00") shouldBe malformed(MalformedReason.Syntax)
            decoded("A2 00 05") shouldBe malformed(MalformedReason.Truncated)
            decoded("") shouldBe malformed(MalformedReason.Truncated)
        }

        test("refuses text that is no UTF-8") {
            decoded("A3 00 02 01 01 02 62 C3 28") shouldBe malformed(MalformedReason.InvalidText)
        }

        test("refuses nesting deeper than a map of text") {
            decoded("A2 00 04 01 A1 61 61 A0") shouldBe malformed(MalformedReason.OverLimit)
        }

        test("refuses a frame larger than the limit before it decodes a byte") {
            val frame = ByteString(ByteArray(Limits.MAX_FRAME_BYTES + 1))
            MessageCodec.decode(frame) shouldBe
                Outcome.Failure(ProtocolFailure.FrameTooLarge((Limits.MAX_FRAME_BYTES + 1).toLong()))
        }
    }

    context("the limits of the fields") {
        test("refuses a token that is empty or too long") {
            MessageCodec.decode(frameOf(MessageType.Hello, number(1), bytes(0))) shouldBe
                malformed(MalformedReason.InvalidValue, HELLO_TOKEN)
            MessageCodec.decode(frameOf(MessageType.Hello, number(1), bytes(Limits.MAX_TOKEN_BYTES + 1))) shouldBe
                malformed(MalformedReason.OverLimit, HELLO_TOKEN)
        }

        test("refuses a protocol beyond the limit") {
            MessageCodec.decode(frameOf(MessageType.Hello, number(Limits.MAX_PROTOCOL + 1L), bytes(1))) shouldBe
                malformed(MalformedReason.OverLimit, "Hello.protocol")
        }

        test("refuses an id of zero and an id beyond a signed long") {
            decoded("A2 00 09 01 00") shouldBe malformed(MalformedReason.InvalidValue, HEALTH_ID)
            decoded("A2 00 09 01 1B FF FF FF FF FF FF FF FF") shouldBe
                malformed(MalformedReason.OverLimit, HEALTH_ID)
        }

        test("refuses a code it does not know") {
            decoded("A3 00 0D 01 01 02 18 63") shouldBe malformed(MalformedReason.InvalidValue, "Fault.code")
            decoded("A3 00 0A 01 01 02 04") shouldBe malformed(MalformedReason.InvalidValue, "HealthReply.status")
            decoded("A2 00 10 01 00") shouldBe malformed(MalformedReason.InvalidValue, "Bye.reason")
            MessageCodec.decode(
                frameOf(MessageType.Log, number(LEVEL_IDS.size + 1L), text("a"), text(""), textMap(emptyMap())),
            ) shouldBe
                malformed(MalformedReason.InvalidValue, "Log.level")
        }

        test("refuses a version that is not a canonical semantic version") {
            MessageCodec.decode(frameOf(MessageType.Ready, number(1), text("1.0"))) shouldBe
                malformed(MalformedReason.InvalidValue, READY_VERSION)
            MessageCodec.decode(frameOf(MessageType.Ready, number(1), text("01.0.0"))) shouldBe
                malformed(MalformedReason.InvalidValue, READY_VERSION)
            MessageCodec.decode(
                frameOf(MessageType.Ready, number(1), text("1.0.0".padEnd(Limits.MAX_VERSION_LENGTH + 1, '0'))),
            ) shouldBe
                malformed(MalformedReason.OverLimit, READY_VERSION)
        }

        test("refuses a part that is not below the total and a part or total out of range") {
            val digest = bytes(Limits.DIGEST_BYTES)
            MessageCodec.decode(frameOf(MessageType.Load, number(1), number(1), digest, bytes(1))) shouldBe
                malformed(MalformedReason.InvalidValue, "Load.part")
            MessageCodec.decode(frameOf(MessageType.Load, number(0), number(0), digest, bytes(1))) shouldBe
                malformed(MalformedReason.InvalidValue, "Load.total")
            MessageCodec.decode(
                frameOf(MessageType.Load, number(0), number(1), bytes(Limits.DIGEST_BYTES - 1), bytes(1)),
            ) shouldBe
                malformed(MalformedReason.InvalidValue, "Load.digest")
            MessageCodec.decode(frameOf(MessageType.Load, number(0), number(1), digest, bytes(0))) shouldBe
                malformed(MalformedReason.InvalidValue, "Load.bytes")
            val tooLarge = bytes(Limits.MAX_PART_BYTES + 1)
            MessageCodec.decode(frameOf(MessageType.Load, number(0), number(1), digest, tooLarge)) shouldBe
                malformed(MalformedReason.OverLimit, "Load.bytes")
        }

        test("refuses a channel name that breaks the rule of channel names") {
            MessageCodec.decode(frameOf(MessageType.Notify, text("A B"), bytes(0))) shouldBe
                malformed(MalformedReason.InvalidValue, "Notify.channel")
            val long = text("a".repeat(Limits.MAX_CHANNEL_LENGTH + 1))
            MessageCodec.decode(frameOf(MessageType.Call, number(1), long, bytes(0))) shouldBe
                malformed(MalformedReason.OverLimit, "Call.channel")
        }

        test("refuses an empty logger, an empty key and text beyond its limit") {
            val fields = textMap(emptyMap())
            MessageCodec.decode(frameOf(MessageType.Log, INFO, text(""), text(""), fields)) shouldBe
                malformed(MalformedReason.InvalidValue, LOG_LOGGER)
            val logger = text("a".repeat(Limits.MAX_LOGGER_LENGTH + 1))
            MessageCodec.decode(frameOf(MessageType.Log, INFO, logger, text(""), fields)) shouldBe
                malformed(MalformedReason.OverLimit, LOG_LOGGER)
            MessageCodec.decode(frameOf(MessageType.Settings, textMap(mapOf("" to "")))) shouldBe
                malformed(MalformedReason.InvalidValue, SETTINGS_VALUES)
            val value = "v".repeat(Limits.MAX_SETTING_VALUE_LENGTH + 1)
            MessageCodec.decode(frameOf(MessageType.Settings, textMap(mapOf("key" to value)))) shouldBe
                malformed(MalformedReason.OverLimit, SETTINGS_VALUES)
        }

        test("refuses more log fields and more settings than the limit") {
            val fields = textMap((0..Limits.MAX_LOG_FIELDS).associate { index -> "f$index" to "v" })
            MessageCodec.decode(frameOf(MessageType.Log, INFO, text("a"), text(""), fields)) shouldBe
                malformed(MalformedReason.OverLimit, "Log.fields")
            val settings = textMap((0..Limits.MAX_SETTINGS).associate { index -> "k$index" to "v" })
            MessageCodec.decode(frameOf(MessageType.Settings, settings)) shouldBe malformed(MalformedReason.OverLimit)
        }
    }
})
