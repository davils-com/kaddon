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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.pipeline.PipelineCall
import com.davils.kaddon.core.pipeline.PipelineDefinition
import com.davils.kaddon.core.pipeline.PipelinePhase

internal class Interception<S : Any, X : Any>(
    val definition: PipelineDefinition<S, X>,
    val phase: PipelinePhase,
    val addon: AddonId,
    val sequence: Int,
    private val interceptor: suspend PipelineCall<S, X>.(subject: S) -> Unit,
) {
    val name: String get() = definition.name

    fun stepOf(member: Member<*, *>): Step = Step(
        addon = addon,
        phase = phase,
        origin = member.originContext,
        leases = member.leases,
    ) { execution, step ->
        val call = TypedCall(execution = execution, definition = definition, step = step)
        call.interceptor(call.subject)
    }
}
