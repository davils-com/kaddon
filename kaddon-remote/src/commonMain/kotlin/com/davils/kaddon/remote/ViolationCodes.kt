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

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The stable codes of the violations the options of a session report. Their values never change once released.
 *
 * @since 1.0.0
 */
public object ViolationCodes {
    /**
     * A limit of a session lies outside 1 and its hard maximum in [Limits].
     *
     * @since 1.0.0
     */
    public val INVALID_LIMIT: ViolationCode = ViolationCode("kaddon.remote.invalid-limit")

    /**
     * A timeout of a session is not positive or longer than [Limits.MAX_TIMEOUT].
     *
     * @since 1.0.0
     */
    public val INVALID_TIMEOUT: ViolationCode = ViolationCode("kaddon.remote.invalid-timeout")
}
