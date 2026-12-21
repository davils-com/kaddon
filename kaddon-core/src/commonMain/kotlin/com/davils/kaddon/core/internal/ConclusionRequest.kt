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

package com.davils.kaddon.core.internal

import com.davils.kaddon.core.ViolationCodes
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

internal class ConclusionRequest(private val reason: String, private val previous: ConclusionState) : Validatable {
    override fun ValidationScope.validate() {
        if (!DOTTED_NAME.matches(reason)) fail(::reason, DOTTED_NAME_MESSAGE, ViolationCodes.INVALID_REASON)
        when (previous) {
            ConclusionState.Open -> Unit
            ConclusionState.Closed -> fail(OUTSIDE_START, ViolationCodes.CONCLUDE_OUTSIDE_START)
            is ConclusionState.Concluded -> fail(CONCLUDED, ViolationCodes.ALREADY_CONCLUDED)
        }
    }

    companion object {
        const val SUBJECT: String = "conclusion of the start"

        private const val OUTSIDE_START: String = "is allowed only while the addon starts with its host"
        private const val CONCLUDED: String = "was made before"
    }
}
