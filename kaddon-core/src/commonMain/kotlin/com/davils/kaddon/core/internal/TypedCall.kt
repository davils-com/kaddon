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

internal class TypedCall<S : Any, X : Any>(
    private val execution: Execution,
    private val definition: PipelineDefinition<S, X>,
    private val step: Step,
) : PipelineCall<S, X> {
    override val context: X get() = definition.contextOf(execution.context)

    override val subject: S get() = definition.subjectOf(execution.subject)

    override val phase: PipelinePhase get() = step.phase

    override val addon: AddonId get() = step.addon

    override suspend fun proceed() {
        execution.proceed()
    }

    override suspend fun proceedWith(subject: S) {
        execution.proceedWith(subject)
    }

    override fun finish() {
        execution.finish()
    }

    override fun toString(): String = "PipelineCall(${definition.name}, addon=$addon, phase=$phase)"
}
