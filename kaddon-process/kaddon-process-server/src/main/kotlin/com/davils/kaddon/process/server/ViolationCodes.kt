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

package com.davils.kaddon.process.server

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The violation codes of process isolation.
 *
 * @since 1.0.0
 */
public object ViolationCodes {
    /**
     * A [ProcessIsolationBuilder] names no process launcher.
     *
     * @since 1.0.0
     */
    public val MISSING_LAUNCHER: ViolationCode = ViolationCode("kaddon.process.server.missing-launcher")

    /**
     * A [ProcessIsolationBuilder] names no command of the client.
     *
     * @since 1.0.0
     */
    public val MISSING_COMMAND: ViolationCode = ViolationCode("kaddon.process.server.missing-command")

    /**
     * A [ProcessIsolationBuilder] names no addresses.
     *
     * @since 1.0.0
     */
    public val MISSING_ADDRESSES: ViolationCode = ViolationCode("kaddon.process.server.missing-addresses")

    /**
     * A [ProcessIsolationBuilder] names no verifier.
     *
     * @since 1.0.0
     */
    public val MISSING_VERIFIER: ViolationCode = ViolationCode("kaddon.process.server.missing-verifier")

    /**
     * A timeout is not positive or longer than [Limits.MAX_TIMEOUT].
     *
     * @since 1.0.0
     */
    public val INVALID_TIMEOUT: ViolationCode = ViolationCode("kaddon.process.server.invalid-timeout")

    /**
     * The stable period of a [RestartPolicy.backoff] is shorter than [Limits.MIN_STABLE_AFTER] or longer than
     * [Limits.MAX_STABLE_AFTER].
     *
     * @since 1.0.0
     */
    public val INVALID_STABLE_PERIOD: ViolationCode = ViolationCode("kaddon.process.server.invalid-stable-period")
}
