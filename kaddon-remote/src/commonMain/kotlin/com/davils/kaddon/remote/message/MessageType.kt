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
 * The type of a message, with the number that names it on the wire, under key 0 of its map. The numbers never change
 * once released.
 *
 * @property id the number on the wire.
 * @since 1.0.0
 */
public enum class MessageType(public val id: Int) {
    /**
     * An addon process opens the session with the version of the protocol and the token the server gave it. Sent by
     * the addon process.
     *
     * @since 1.0.0
     */
    Hello(id = 1),

    /**
     * The server accepts the `Hello`: the version of the protocol and its own version. Sent by the server.
     *
     * @since 1.0.0
     */
    Ready(id = 2),

    /**
     * One part of the archive the addon process loads. Sent by the server.
     *
     * @since 1.0.0
     */
    Load(id = 3),

    /**
     * The settings of the addon. Sent by the server.
     *
     * @since 1.0.0
     */
    Settings(id = 4),

    /**
     * The server asks the addon process to start its addon. Sent by the server.
     *
     * @since 1.0.0
     */
    Start(id = 5),

    /**
     * The addon process started its addon. Sent by the addon process.
     *
     * @since 1.0.0
     */
    Started(id = 6),

    /**
     * The server asks the addon process to stop its addon. Sent by the server.
     *
     * @since 1.0.0
     */
    Stop(id = 7),

    /**
     * The addon process stopped its addon. Sent by the addon process.
     *
     * @since 1.0.0
     */
    Stopped(id = 8),

    /**
     * The server asks for the health of the addon. Sent by the server.
     *
     * @since 1.0.0
     */
    Health(id = 9),

    /**
     * The addon process answers a `Health`. Sent by the addon process.
     *
     * @since 1.0.0
     */
    HealthReply(id = 10),

    /**
     * The server calls a channel of the addon. Sent by the server.
     *
     * @since 1.0.0
     */
    Call(id = 11),

    /**
     * The addon process answers a `Call`. Sent by the addon process.
     *
     * @since 1.0.0
     */
    Reply(id = 12),

    /**
     * The addon process could not answer a `Call` or a `Health`. Sent by the addon process.
     *
     * @since 1.0.0
     */
    Fault(id = 13),

    /**
     * The addon process publishes a notification on a channel. Sent by the addon process.
     *
     * @since 1.0.0
     */
    Notify(id = 14),

    /**
     * The addon process hands the server a log record. Sent by the addon process.
     *
     * @since 1.0.0
     */
    Log(id = 15),

    /**
     * Either side ends the session. Sent by either side.
     *
     * @since 1.0.0
     */
    Bye(id = 16),
}
