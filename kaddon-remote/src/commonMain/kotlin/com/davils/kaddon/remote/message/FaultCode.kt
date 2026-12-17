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
 * Why an addon process could not answer a call, as a `Fault` names it on the wire: a closed set, so that no message
 * or stack trace of the addon process ever reaches the server. The numbers never change once released.
 *
 * @property id the number on the wire.
 * @since 1.0.0
 */
public enum class FaultCode(public val id: Int) {
    /**
     * The addon process serves no channel of that name.
     *
     * @since 1.0.0
     */
    UnknownChannel(id = 1),

    /**
     * The codec of the channel refused the request.
     *
     * @since 1.0.0
     */
    Malformed(id = 2),

    /**
     * The handler of the channel failed.
     *
     * @since 1.0.0
     */
    Failed(id = 3),

    /**
     * The addon is not started, or stopped already.
     *
     * @since 1.0.0
     */
    Unavailable(id = 4),

    /**
     * The addon process serves as many calls as it may at once.
     *
     * @since 1.0.0
     */
    Busy(id = 5),

    /**
     * The response is larger than [com.davils.kaddon.remote.Limits.MAX_PAYLOAD_BYTES].
     *
     * @since 1.0.0
     */
    TooLarge(id = 6),
}
