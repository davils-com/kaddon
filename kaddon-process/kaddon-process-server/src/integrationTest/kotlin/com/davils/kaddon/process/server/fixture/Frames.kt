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

package com.davils.kaddon.process.server.fixture

import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.MessageCodec
import com.davils.kore.core.outcome.getOrNull
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.append
import kotlinx.io.bytestring.buildByteString

private const val HEADER_BYTES: Int = 4
private const val BYTE_BITS: Int = 8

internal val OVERSIZE: ByteString = ByteString(0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())

internal fun messageOf(frame: ByteString): Message? {
    val body = frame.substring(HEADER_BYTES)
    return MessageCodec.decode(body).getOrNull()
}

internal fun frameOf(message: Message): ByteString {
    val body = MessageCodec.encode(message)
    return buildByteString(HEADER_BYTES + body.size) {
        for (index in HEADER_BYTES - 1 downTo 0) append((body.size shr index * BYTE_BITS).toByte())
        append(body)
    }
}

internal fun flipped(bytes: ByteString): ByteString {
    val copy = bytes.toByteArray()
    copy[copy.lastIndex] = copy.last().inc()
    return ByteString(copy)
}
