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
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.internal.readMessage
import com.davils.kaddon.remote.internal.writeMessage
import com.davils.kore.core.outcome.Outcome
import kotlinx.io.bytestring.ByteString

/**
 * The codec of the messages of the protocol: one map of CBOR per message, by RFC 8949, with the number of its
 * [MessageType] under key 0 and its fields under the keys 1 and up, in the order of their declaration.
 *
 * [encode] writes the deterministic encoding of RFC 8949 section 4.2.1 with the codec of krypt-cose, so equal
 * messages encode to the same bytes. [decode] reads at most [Limits.MAX_FRAME_BYTES] bytes with the strict and bounded
 * reader of krypt-cose in its deterministic mode, which refuses indefinite lengths, duplicate keys, invalid UTF-8,
 * an encoding that is not deterministic and bytes after the item. It then refuses a body that is no map, an unknown
 * type, a key the type does not know, a missing key, a value of the wrong type and every field beyond its limit in
 * [Limits] or outside its values, each with a typed [ProtocolFailure.Malformed]. It never throws for any input.
 *
 * Stateless and thread-safe.
 *
 * @since 1.0.0
 */
public object MessageCodec {
    /**
     * Writes [message] in the deterministic encoding.
     *
     * @param message the message.
     * @return the body of its frame, at most [Limits.MAX_FRAME_BYTES] bytes.
     * @since 1.0.0
     */
    public fun encode(message: Message): ByteString = writeMessage(message)

    /**
     * Reads a message from [bytes].
     *
     * @param bytes the body of a frame, possibly from an attacker.
     * @return the message, or [ProtocolFailure.FrameTooLarge] or [ProtocolFailure.Malformed].
     * @since 1.0.0
     */
    public fun decode(bytes: ByteString): Outcome<Message, ProtocolFailure> = readMessage(bytes)
}
