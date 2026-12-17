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

package com.davils.kaddon.remote.fixture

import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.channel.ChannelName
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
import com.davils.kaddon.remote.message.Notify
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.message.Reply
import com.davils.kaddon.remote.message.Settings
import com.davils.kaddon.remote.message.Start
import com.davils.kaddon.remote.message.Started
import com.davils.kaddon.remote.message.Stop
import com.davils.kaddon.remote.message.Stopped
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.kheck.LogLevel
import io.kotest.property.Arb
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.az
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.byteArray
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.constant
import io.kotest.property.arbitrary.cyrillic
import io.kotest.property.arbitrary.egyptianHieroglyphs
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.flatMap
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.of
import io.kotest.property.arbitrary.string
import io.kotest.property.arbitrary.withEdgecases
import kotlinx.io.bytestring.ByteString

private const val MAX_SAMPLE_BYTES: Int = 512
private const val MAX_PARTS: Int = 8
private const val MAX_MAP_SIZE: Int = 6
private const val MAX_SEGMENTS: Int = 3
private const val MAX_SEGMENT_LENGTH: Int = 8
private const val MAX_VERSION_NUMBER: Int = 10_000

internal fun bytesArb(sizes: IntRange): Arb<ByteString> =
    Arb.byteArray(Arb.int(sizes), Arb.byte()).map { array -> ByteString(array) }

internal val textArb: Arb<String> = Arb.choice(
    Arb.string(0..MAX_SAMPLE_BYTES / 2, Codepoint.az()),
    Arb.string(0..MAX_SAMPLE_BYTES / 4, Codepoint.egyptianHieroglyphs()),
    Arb.string(0..MAX_SAMPLE_BYTES / 4, Codepoint.cyrillic()),
)

internal val nameArb: Arb<String> = Arb.string(1..MAX_SEGMENT_LENGTH * 2, Codepoint.az())

internal val channelArb: Arb<ChannelName> = Arb
    .list(Arb.string(1..MAX_SEGMENT_LENGTH, Codepoint.az()), 1..MAX_SEGMENTS)
    .map { segments -> ChannelName(segments.joinToString(separator = ".")) }

internal val idArb: Arb<Long> = Arb.long(1L..Long.MAX_VALUE).withEdgecases(1L, Long.MAX_VALUE)

internal val versionArb: Arb<SemanticVersion> = Arb.bind(
    Arb.int(0..MAX_VERSION_NUMBER),
    Arb.int(0..MAX_VERSION_NUMBER),
    Arb.int(0..MAX_VERSION_NUMBER),
) { major, minor, patch -> SemanticVersion(major = major, minor = minor, patch = patch) }

private val entryArb: Arb<Pair<String, String>> =
    Arb.bind(genA = nameArb, genB = Arb.string(0..MAX_SAMPLE_BYTES / 8, Codepoint.az())) { key, value -> key to value }

private val textMapArb: Arb<Map<String, String>> =
    Arb.list(entryArb).map { entries -> entries.take(MAX_MAP_SIZE).toMap() }

private val helloArb: Arb<Message> = Arb.bind(
    genA = Arb.int(0..Limits.MAX_PROTOCOL),
    genB = bytesArb(1..Limits.MAX_TOKEN_BYTES),
) { protocol, token -> Hello(protocol = protocol, token = token) }

private val readyArb: Arb<Message> = Arb.bind(genA = Arb.int(0..Limits.MAX_PROTOCOL), genB = versionArb) {
        protocol,
        version,
    ->
    Ready(protocol = protocol, version = version)
}

private val loadArb: Arb<Message> = Arb.int(1..MAX_PARTS).flatMap { total ->
    Arb.bind(
        genA = Arb.int(0..<total),
        genB = bytesArb(Limits.DIGEST_BYTES..Limits.DIGEST_BYTES),
        genC = bytesArb(1..MAX_SAMPLE_BYTES),
    ) { part, digest, bytes -> Load(part = part, total = total, digest = digest, bytes = bytes) }
}

private val logArb: Arb<Message> = Arb.bind(
    genA = Arb.of(LogLevel.Trace, LogLevel.Debug, LogLevel.Info, LogLevel.Warn, LogLevel.Error),
    genB = nameArb,
    genC = Arb.string(0..Limits.MAX_LOG_MESSAGE_LENGTH / 4, Codepoint.az()),
    genD = textMapArb,
) { level, logger, text, fields -> Log(level = level, logger = logger, message = text, fields = fields) }

private val exchangeArb: Arb<Message> = Arb.choice(
    idArb.map { id -> Health(id) },
    Arb.bind(idArb, Arb.enum<HealthStatus>()) { id, status -> HealthReply(id = id, status = status) },
    Arb.bind(idArb, channelArb, bytesArb(0..MAX_SAMPLE_BYTES)) { id, channel, payload ->
        Call(id = id, channel = channel, payload = payload)
    },
    Arb.bind(idArb, bytesArb(0..MAX_SAMPLE_BYTES)) { id, payload -> Reply(id = id, payload = payload) },
    Arb.bind(idArb, Arb.enum<FaultCode>()) { id, code -> Fault(id = id, code = code) },
    Arb.bind(channelArb, bytesArb(0..MAX_SAMPLE_BYTES)) { channel, payload ->
        Notify(
            channel = channel,
            payload = payload,
        )
    },
)

internal val messageArb: Arb<Message> = Arb.choice(
    helloArb,
    readyArb,
    loadArb,
    textMapArb.map { values -> Settings(values) },
    Arb.constant(Start),
    Arb.constant(Started),
    Arb.constant(Stop),
    Arb.constant(Stopped),
    exchangeArb,
    logArb,
    Arb.enum<ByeReason>().map { reason -> Bye(reason) },
)
