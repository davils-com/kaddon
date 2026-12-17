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

package com.davils.kaddon.remote.session

import kotlinx.io.bytestring.ByteString

/**
 * A stream of bytes between a server and an addon process, such as a connection of Konnect over a Unix domain socket or
 * a named pipe, or a pair of channels in memory for a test.
 *
 * A session owns its connection: it sends with [send] from one coroutine at a time, receives with [receive] from one
 * coroutine and closes it once. The session cuts the stream into frames itself, so [receive] may return any part of
 * the stream, as a socket does. A failure of [send] or [receive] ends the session as
 * [com.davils.kaddon.remote.message.ByeReason.Disconnected].
 *
 * @since 1.0.0
 */
public interface Connection {
    /**
     * Sends [bytes], suspending while the other side does not take them.
     *
     * @param bytes the bytes, at most 4 bytes more than [com.davils.kaddon.remote.Limits.MAX_FRAME_BYTES].
     * @since 1.0.0
     */
    public suspend fun send(bytes: ByteString)

    /**
     * Receives the next bytes of the stream, suspending until some arrived.
     *
     * @return at least one byte, or `null` once the stream ended.
     * @since 1.0.0
     */
    public suspend fun receive(): ByteString?

    /**
     * Closes the connection; a second call does nothing. A [receive] or [send] that waits ends.
     *
     * @since 1.0.0
     */
    public fun close()
}
