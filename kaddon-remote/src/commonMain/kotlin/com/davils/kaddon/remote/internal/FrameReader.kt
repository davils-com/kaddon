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
import com.davils.kore.core.outcome.Outcome
import kotlinx.io.bytestring.ByteString

internal const val HEADER_BYTES: Int = 4
private const val BYTE_BITS: Int = 8
private const val BYTE_MASK: Long = 0xFF

internal class FrameReader {
    private val header: ByteArray = ByteArray(HEADER_BYTES)
    private var headerFilled: Int = 0
    private var body: ByteArray = ByteArray(0)
    private var bodyFilled: Int = 0
    private var isInBody: Boolean = false

    fun feed(chunk: ByteString): Outcome<List<ByteString>, ProtocolFailure> {
        val frames = mutableListOf<ByteString>()
        var offset = 0
        var refusal: ProtocolFailure? = null
        while (refusal == null && offset < chunk.size) {
            offset = fillHeader(chunk, offset)
            refusal = beginBody()
            offset = fillBody(chunk, offset)
            completed()?.let(frames::add)
        }
        return refusal?.let { failure -> Outcome.Failure(failure) } ?: Outcome.Success(frames)
    }

    private fun fillHeader(chunk: ByteString, offset: Int): Int {
        if (isInBody) return offset
        val taken = minOf(a = HEADER_BYTES - headerFilled, b = chunk.size - offset)
        chunk.copyInto(
            destination = header,
            destinationOffset = headerFilled,
            startIndex = offset,
            endIndex = offset + taken,
        )
        headerFilled += taken
        return offset + taken
    }

    private fun beginBody(): ProtocolFailure? {
        if (isInBody || headerFilled < HEADER_BYTES) return null
        return allocated(header.fold(0L) { size, byte -> size shl BYTE_BITS or (byte.toLong() and BYTE_MASK) })
    }

    private fun allocated(size: Long): ProtocolFailure? {
        if (size > Limits.MAX_FRAME_BYTES) return ProtocolFailure.FrameTooLarge(size)
        body = ByteArray(size.toInt())
        bodyFilled = 0
        isInBody = true
        return null
    }

    private fun fillBody(chunk: ByteString, offset: Int): Int {
        if (!isInBody) return offset
        val taken = minOf(a = body.size - bodyFilled, b = chunk.size - offset)
        chunk.copyInto(
            destination = body,
            destinationOffset = bodyFilled,
            startIndex = offset,
            endIndex = offset + taken,
        )
        bodyFilled += taken
        return offset + taken
    }

    private fun completed(): ByteString? {
        if (!isInBody || bodyFilled < body.size) return null
        isInBody = false
        headerFilled = 0
        return ByteString(body)
    }
}
