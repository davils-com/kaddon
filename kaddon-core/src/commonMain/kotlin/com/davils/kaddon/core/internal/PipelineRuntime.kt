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

import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.pipeline.PipelineDefinition
import com.davils.kaddon.core.pipeline.PipelineResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext

internal class PipelineRuntime(
    private val steps: List<Step>,
    private val owner: Leases,
    private val telemetry: PipelineTelemetry,
) {
    suspend fun <S : Any, X : Any> execute(
        definition: PipelineDefinition<S, X>,
        subject: S,
        context: X,
    ): PipelineResult<S> {
        val depth = PipelineDepth.of(currentCoroutineContext())
        if (depth >= Limits.MAX_PIPELINE_DEPTH) return PipelineResult.TooDeep
        return owned(definition = definition, subject = subject, context = context, depth = depth)
    }

    private suspend fun <S : Any, X : Any> owned(
        definition: PipelineDefinition<S, X>,
        subject: S,
        context: X,
        depth: Int,
    ): PipelineResult<S> {
        if (!owner.acquire()) return PipelineResult.Unavailable
        try {
            return telemetry.traced(definition.name) {
                run(definition = definition, subject = subject, context = context, depth = depth)
            }
        } finally {
            owner.release()
        }
    }

    private suspend fun <S : Any, X : Any> run(
        definition: PipelineDefinition<S, X>,
        subject: S,
        context: X,
        depth: Int,
    ): PipelineResult<S> {
        val name = definition.name
        val execution = Execution(
            steps = steps,
            subject = subject,
            context = context,
            policy = definition.failurePolicy,
            onFailure = { step, cause -> telemetry.failed(pipeline = name, step = step, cause = cause) },
        )
        withContext(PipelineDepth(depth + 1)) { execution.proceed() }
        return execution.resultOf(definition)
    }
}
