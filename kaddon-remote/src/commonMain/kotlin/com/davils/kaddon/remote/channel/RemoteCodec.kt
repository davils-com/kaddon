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

import com.davils.kore.core.outcome.Outcome
import kotlinx.io.bytestring.ByteString

/**
 * Turns the values of a channel into the payload of a message and back.
 *
 * [decode] reads bytes from the other side of a session, which may be hostile: an implementation bounds what it reads,
 * refuses every input it cannot read completely with a [CodecFailure] instead of throwing, and never uses Java
 * serialization. An implementation is stateless and thread-safe. [com.davils.kaddon.remote.channel.RemoteCodecs] has
 * codecs for bytes and for text to build on.
 *
 * @param T the type of the values.
 * @since 1.0.0
 */
public interface RemoteCodec<T> {
    /**
     * Writes [value].
     *
     * @param value the value.
     * @return the payload, which a session sends only if it has at most
     *   [com.davils.kaddon.remote.Limits.MAX_PAYLOAD_BYTES] bytes.
     * @since 1.0.0
     */
    public fun encode(value: T): ByteString

    /**
     * Reads a value from [bytes].
     *
     * @param bytes the payload, possibly from an attacker.
     * @return the value, or why it was refused.
     * @since 1.0.0
     */
    public fun decode(bytes: ByteString): Outcome<T, CodecFailure>
}
