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

package com.davils.kaddon.remote

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import com.davils.kaddon.core.Limits as CoreLimits

/**
 * The hard limits of the protocol between a server and an addon process. Both sides check them before the work grows
 * with the input: the length of a frame before its bytes are allocated, every field of a message before the message
 * exists.
 *
 * @since 1.0.0
 */
public object Limits {
    /**
     * The most bytes of the body of one frame: 16 MiB.
     *
     * @since 1.0.0
     */
    public const val MAX_FRAME_BYTES: Int = 16_777_216

    /**
     * The most bytes of the payload of one call, reply or notification: 8 MiB.
     *
     * @since 1.0.0
     */
    public const val MAX_PAYLOAD_BYTES: Int = 8_388_608

    /**
     * The most bytes of one part of an archive that a server sends in a `Load` message: 1 MiB.
     *
     * @since 1.0.0
     */
    public const val MAX_PART_BYTES: Int = 1_048_576

    /**
     * The most bytes of an archive sent to an addon process: 1 GiB.
     *
     * @since 1.0.0
     */
    public const val MAX_ARCHIVE_BYTES: Int = 1_073_741_824

    /**
     * The most parts of one archive.
     *
     * @since 1.0.0
     */
    public const val MAX_PARTS: Int = MAX_ARCHIVE_BYTES / MAX_PART_BYTES

    /**
     * The number of bytes of the digest of an archive, a SHA-256 digest.
     *
     * @since 1.0.0
     */
    public const val DIGEST_BYTES: Int = 32

    /**
     * The most bytes of the token an addon process presents in its `Hello`.
     *
     * @since 1.0.0
     */
    public const val MAX_TOKEN_BYTES: Int = 64

    /**
     * The highest version of the protocol a message may name.
     *
     * @since 1.0.0
     */
    public const val MAX_PROTOCOL: Int = 65_535

    /**
     * The longest text of a version, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_VERSION_LENGTH: Int = 64

    /**
     * The longest name of a channel, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_CHANNEL_LENGTH: Int = CoreLimits.MAX_NAME_LENGTH

    /**
     * The most entries of the settings of an addon.
     *
     * @since 1.0.0
     */
    public const val MAX_SETTINGS: Int = 256

    /**
     * The longest key of a setting, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_SETTING_KEY_LENGTH: Int = 128

    /**
     * The longest value of a setting, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_SETTING_VALUE_LENGTH: Int = 4_096

    /**
     * The longest name of the logger of a log record, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_LOGGER_LENGTH: Int = 128

    /**
     * The longest message of a log record, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_LOG_MESSAGE_LENGTH: Int = 1_024

    /**
     * The most fields of one log record.
     *
     * @since 1.0.0
     */
    public const val MAX_LOG_FIELDS: Int = 16

    /**
     * The longest name of a field of a log record, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_LOG_FIELD_NAME_LENGTH: Int = 64

    /**
     * The longest value of a field of a log record, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_LOG_FIELD_VALUE_LENGTH: Int = 256

    /**
     * The longest text the text codec of [com.davils.kaddon.remote.channel.RemoteCodecs] takes, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_TEXT_LENGTH: Int = 1_048_576

    /**
     * The most calls and health checks one side may wait for at once.
     *
     * @since 1.0.0
     */
    public const val MAX_IN_FLIGHT: Int = 1_024

    /**
     * The most notifications each collector of a channel buffers, and the most log records each collector of the logs
     * of a server buffers.
     *
     * @since 1.0.0
     */
    public const val MAX_NOTIFICATION_BUFFER: Int = 4_096

    /**
     * The most log records a server takes from an addon process per second.
     *
     * @since 1.0.0
     */
    public const val MAX_LOG_RATE: Int = 10_000

    /**
     * The most ids of answered or abandoned calls a session remembers to tell a duplicate reply from a late one.
     *
     * @since 1.0.0
     */
    public const val MAX_REMEMBERED_IDS: Int = 1_024

    /**
     * The longest timeout of a session.
     *
     * @since 1.0.0
     */
    public val MAX_TIMEOUT: Duration = CoreLimits.MAX_TIMEOUT

    /**
     * How long a session tries to send its `Bye` before it closes the connection anyway.
     *
     * @since 1.0.0
     */
    public val BYE_TIMEOUT: Duration = 1.seconds
}
