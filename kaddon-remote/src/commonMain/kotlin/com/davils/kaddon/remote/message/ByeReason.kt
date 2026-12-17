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
 * Why a session ended, as a `Bye` names it on the wire. The numbers never change once released.
 *
 * @property id the number on the wire.
 * @since 1.0.0
 */
public enum class ByeReason(public val id: Int) {
    /**
     * One side asked for the end, such as a server that shuts down.
     *
     * @since 1.0.0
     */
    Requested(id = 1),

    /**
     * The other side speaks another version of the protocol.
     *
     * @since 1.0.0
     */
    Unsupported(id = 2),

    /**
     * The addon process presented a wrong token.
     *
     * @since 1.0.0
     */
    Unauthorized(id = 3),

    /**
     * The other side broke the protocol.
     *
     * @since 1.0.0
     */
    Violation(id = 4),

    /**
     * The other side did not answer the handshake in time.
     *
     * @since 1.0.0
     */
    TimedOut(id = 5),

    /**
     * The side that sends it failed, such as an addon process whose addon did not start.
     *
     * @since 1.0.0
     */
    Failed(id = 6),

    /**
     * The connection ended without a `Bye`; a session uses it for the state it closes in.
     *
     * @since 1.0.0
     */
    Disconnected(id = 7),
}
