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

import com.davils.kaddon.remote.channel.CodecFailure
import com.davils.kaddon.remote.channel.RemoteCodec
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString

private const val MAX_BYTES_PER_UNIT: Int = 3

internal class TextCodec(private val maxLength: Int) : RemoteCodec<String> {
    override fun encode(value: String): ByteString {
        require(isText(value, maxLength)) { "The text is too long or holds a lone surrogate" }
        return value.encodeToByteString()
    }

    override fun decode(bytes: ByteString): Outcome<String, CodecFailure> {
        if (bytes.size.toLong() > maxLength.toLong() * MAX_BYTES_PER_UNIT) return Outcome.Failure(CodecFailure.TooLarge)
        val array = bytes.toByteArray()
        val text = isolated { array.decodeToString(throwOnInvalidSequence = true) }
        return text.fold(onSuccess = ::bounded, onFailure = { Outcome.Failure(CodecFailure.Malformed) })
    }

    private fun bounded(text: String): Outcome<String, CodecFailure> {
        if (text.length > maxLength) return Outcome.Failure(CodecFailure.TooLarge)
        return Outcome.Success(text)
    }

    override fun equals(other: Any?): Boolean = other is TextCodec && other.maxLength == maxLength

    override fun hashCode(): Int = maxLength

    override fun toString(): String = "RemoteCodecs.text(maxLength=$maxLength)"
}
