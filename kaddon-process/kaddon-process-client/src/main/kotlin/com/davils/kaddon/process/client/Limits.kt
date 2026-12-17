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

package com.davils.kaddon.process.client

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The limits of a client and of what a server hands it.
 *
 * @since 1.0.0
 */
public object Limits {
    /**
     * The number of random bytes of the one-time token a server creates for every start of a client.
     *
     * @since 1.0.0
     */
    public const val TOKEN_BYTES: Int = 32

    /**
     * The longest text of an address in [ClientEnvironment.ADDRESS], in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_ADDRESS_LENGTH: Int = 1_024

    /**
     * The most log records a client holds for its server while earlier records are still being sent; the oldest is
     * dropped beyond it.
     *
     * @since 1.0.0
     */
    public const val LOG_BACKLOG: Int = 256

    /**
     * How long a client waits for its server to close the session after the addon stopped or failed.
     *
     * @since 1.0.0
     */
    public val CLOSE_TIMEOUT: Duration = 5.seconds
}
