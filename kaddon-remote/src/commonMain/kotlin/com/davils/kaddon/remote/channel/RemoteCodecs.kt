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
import com.davils.kaddon.remote.internal.BytesCodec
import com.davils.kaddon.remote.internal.TextCodec
import kotlinx.io.bytestring.ByteString

/**
 * The codecs every channel can build on.
 *
 * @since 1.0.0
 */
public object RemoteCodecs {
    /**
     * The codec of bytes as they are: it refuses more than [Limits.MAX_PAYLOAD_BYTES] bytes with
     * [CodecFailure.TooLarge].
     *
     * @since 1.0.0
     */
    public val bytes: RemoteCodec<ByteString> = BytesCodec

    /**
     * Returns the codec of text in UTF-8.
     *
     * Its decoder refuses more than [maxLength] UTF-16 code units, and more than three bytes per code unit before it
     * decodes a byte, with [CodecFailure.TooLarge], and every sequence that is no valid UTF-8, such as an overlong
     * form or an encoded surrogate, with [CodecFailure.Malformed]. Its encoder refuses a text longer than [maxLength]
     * or with a lone surrogate.
     *
     * @param maxLength the longest text, from 0 to [Limits.MAX_TEXT_LENGTH] UTF-16 code units; [Limits.MAX_TEXT_LENGTH]
     *   by default.
     * @return the codec, whose encoder throws [IllegalArgumentException] for a text it refuses.
     * @throws IllegalArgumentException if [maxLength] is out of its range.
     * @since 1.0.0
     */
    public fun text(maxLength: Int = Limits.MAX_TEXT_LENGTH): RemoteCodec<String> {
        require(maxLength in 0..Limits.MAX_TEXT_LENGTH) { "The longest text is from 0 to ${Limits.MAX_TEXT_LENGTH}" }
        return TextCodec(maxLength)
    }
}
