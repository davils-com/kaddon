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

/**
 * A message of the protocol between a server and an addon process, one per frame.
 *
 * Every message is immutable and checks its fields against [com.davils.kaddon.remote.Limits] when it is created, so
 * that every message that exists fits into one frame. [MessageCodec] writes it as a map of CBOR with integer keys in
 * the deterministic encoding of RFC 8949. Its text form shows numbers, kinds, sizes and names checked by a rule of this
 * library, never a token, a payload, a setting or text of a log record as it came.
 *
 * @since 1.0.0
 */
public sealed interface Message {
    /**
     * The type of the message.
     *
     * @since 1.0.0
     */
    public val type: MessageType
}
