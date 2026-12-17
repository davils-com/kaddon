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
import com.davils.kaddon.remote.MalformedReason
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Call
import com.davils.kaddon.remote.message.Fault
import com.davils.kaddon.remote.message.FaultCode
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.HealthReply
import com.davils.kaddon.remote.message.Hello
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.MessageType
import com.davils.kaddon.remote.message.Notify
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.message.Reply
import com.davils.kaddon.remote.message.Settings
import com.davils.kaddon.remote.message.Start
import com.davils.kaddon.remote.message.Started
import com.davils.kaddon.remote.message.Stop
import com.davils.kaddon.remote.message.Stopped
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.version.SemanticVersion
import com.davils.krypt.cose.cbor.Cbor
import com.davils.krypt.cose.cbor.CborFailure
import com.davils.krypt.cose.cbor.CborInteger
import com.davils.krypt.cose.cbor.CborItem
import com.davils.krypt.cose.cbor.CborLimits
import com.davils.krypt.cose.cbor.CborMap
import kotlinx.io.bytestring.ByteString

private const val WHOLE: String = ""
private const val MAX_DEPTH: Int = 2
private const val MAX_ITEMS: Int = 1_024

private val CBOR_LIMITS: CborLimits = CborLimits(
    maximumBytes = Limits.MAX_FRAME_BYTES,
    maximumDepth = MAX_DEPTH,
    maximumItems = MAX_ITEMS,
    maximumStringBytes = Limits.MAX_PAYLOAD_BYTES,
    maximumMapEntries = Limits.MAX_SETTINGS,
)

private val BYE_IDS: Map<ByeReason, Int> = ByeReason.entries.associateWith(ByeReason::id)

private val FAULT_IDS: Map<FaultCode, Int> = FaultCode.entries.associateWith(FaultCode::id)

internal fun readMessage(bytes: ByteString): Outcome<Message, ProtocolFailure> {
    if (bytes.size > Limits.MAX_FRAME_BYTES) return Outcome.Failure(ProtocolFailure.FrameTooLarge(bytes.size.toLong()))
    return when (val decoded = Cbor.decode(encoded = bytes, limits = CBOR_LIMITS)) {
        is Outcome.Success -> structureOf(decoded.value)
        is Outcome.Failure -> Outcome.Failure(ProtocolFailure.Malformed(reasonOf(decoded.failure), WHOLE))
    }
}

private fun reasonOf(failure: CborFailure): MalformedReason = when (failure) {
    CborFailure.Truncated -> MalformedReason.Truncated
    CborFailure.Malformed, CborFailure.TrailingData -> MalformedReason.Syntax
    CborFailure.InvalidText -> MalformedReason.InvalidText
    CborFailure.NotDeterministic -> MalformedReason.NotDeterministic
    CborFailure.IndefiniteLength -> MalformedReason.IndefiniteLength
    CborFailure.DuplicateKey -> MalformedReason.DuplicateKey
    CborFailure.LimitExceeded -> MalformedReason.OverLimit
}

private fun structureOf(item: CborItem): Outcome<Message, ProtocolFailure> {
    val read = isolated { messageOf(item) }
    return read.fold(onSuccess = { message -> Outcome.Success(message) }, onFailure = ::malformedOf)
}

private fun malformedOf(failure: Throwable): Outcome<Nothing, ProtocolFailure> {
    val refusal = failure as? Refusal ?: Refusal(MalformedReason.InvalidValue, WHOLE)
    return Outcome.Failure(ProtocolFailure.Malformed(refusal.reason, refusal.at))
}

private val READERS: Map<MessageType, (Fields) -> Message> = mapOf<MessageType, (Fields) -> Message>(
    MessageType.Hello to ::helloOf,
    MessageType.Ready to ::readyOf,
    MessageType.Load to ::loadOf,
    MessageType.Settings to { fields -> Settings(fields.textMap(index = 0, bounds = MapBounds.SETTINGS)) },
    MessageType.Start to { _ -> Start },
    MessageType.Started to { _ -> Started },
    MessageType.Stop to { _ -> Stop },
    MessageType.Stopped to { _ -> Stopped },
    MessageType.Health to { fields -> Health(fields.id(0)) },
    MessageType.HealthReply to ::healthReplyOf,
    MessageType.Call to ::callOf,
    MessageType.Reply to { fields -> Reply(id = fields.id(0), payload = fields.payload(1)) },
    MessageType.Fault to { fields -> Fault(id = fields.id(0), code = fields.code(index = 1, ids = FAULT_IDS)) },
    MessageType.Notify to { fields -> Notify(channel = fields.channel(0), payload = fields.payload(1)) },
    MessageType.Log to ::logOf,
    MessageType.Bye to { fields -> Bye(fields.code(index = 0, ids = BYE_IDS)) },
)

private fun messageOf(item: CborItem): Message {
    val map = item as? CborMap ?: throw Refusal(MalformedReason.WrongType, WHOLE)
    val type = typeOf(map)
    val read = READERS.getValue(type)
    return read(Fields(type, map))
}

private fun typeOf(map: CborMap): MessageType {
    val item = map[TYPE_KEY] ?: throw Refusal(MalformedReason.MissingKey, WHOLE)
    val number = item as? CborInteger ?: throw Refusal(MalformedReason.WrongType, WHOLE)
    return typeOf(number)
}

private fun typeOf(number: CborInteger): MessageType {
    val id = number.toLongOrNull()?.takeUnless { number.isNegative }
    val type = MessageType.entries.firstOrNull { entry -> entry.id.toLong() == id }
    return type ?: throw Refusal(MalformedReason.UnknownType, WHOLE)
}

private fun helloOf(fields: Fields): Hello = Hello(
    protocol = fields.number(index = 0, range = 0..Limits.MAX_PROTOCOL),
    token = fields.bytes(index = 1, sizes = 1..Limits.MAX_TOKEN_BYTES),
)

private fun readyOf(fields: Fields): Ready = Ready(
    protocol = fields.number(index = 0, range = 0..Limits.MAX_PROTOCOL),
    version = versionOf(fields),
)

private fun healthReplyOf(fields: Fields): HealthReply =
    HealthReply(id = fields.id(0), status = fields.code(index = 1, ids = HEALTH_IDS))

private fun callOf(fields: Fields): Call =
    Call(id = fields.id(0), channel = fields.channel(1), payload = fields.payload(2))

private fun logOf(fields: Fields): Log = Log(
    level = fields.code(index = 0, ids = LEVEL_IDS),
    logger = fields.name(index = 1, maxLength = Limits.MAX_LOGGER_LENGTH),
    message = fields.text(index = 2, maxLength = Limits.MAX_LOG_MESSAGE_LENGTH),
    fields = fields.textMap(index = 3, bounds = MapBounds.LOG_FIELDS),
)

private fun Fields.payload(index: Int): ByteString = bytes(index = index, sizes = 0..Limits.MAX_PAYLOAD_BYTES)

private fun versionOf(fields: Fields): SemanticVersion {
    val text = fields.text(index = 1, maxLength = Limits.MAX_VERSION_LENGTH)
    val version = SemanticVersion.parseOrNull(text)
    return version ?: throw Refusal(MalformedReason.InvalidValue, "${MessageType.Ready.name}.version")
}

private fun loadOf(fields: Fields): Load {
    val total = fields.number(index = 1, range = 1..Limits.MAX_PARTS)
    val part = fields.number(index = 0, range = 0..Limits.MAX_PARTS)
    if (part >= total) throw Refusal(MalformedReason.InvalidValue, "${MessageType.Load.name}.part")
    return Load(
        part = part,
        total = total,
        digest = fields.bytes(index = 2, sizes = Limits.DIGEST_BYTES..Limits.DIGEST_BYTES),
        bytes = fields.bytes(index = 3, sizes = 1..Limits.MAX_PART_BYTES),
    )
}
