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

package com.davils.kaddon.process.server.internal

import com.davils.kaddon.process.server.Limits
import com.davils.kaddon.process.server.ViolationCodes
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Duration

private const val MESSAGE: String = "must be from Limits.MIN_STABLE_AFTER to Limits.MAX_STABLE_AFTER"

internal class StablePeriod(val stableAfter: Duration) : Validatable {
    override fun ValidationScope.validate() {
        val isAllowed = stableAfter >= Limits.MIN_STABLE_AFTER && stableAfter <= Limits.MAX_STABLE_AFTER
        if (!isAllowed) fail(::stableAfter, MESSAGE, ViolationCodes.INVALID_STABLE_PERIOD)
    }

    override fun toString(): String = "StablePeriod($stableAfter)"
}
