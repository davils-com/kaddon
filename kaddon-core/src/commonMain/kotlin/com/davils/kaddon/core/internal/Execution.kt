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

import com.davils.kaddon.core.pipeline.FailurePolicy
import com.davils.kaddon.core.pipeline.PipelineDefinition
import com.davils.kaddon.core.pipeline.PipelineResult
import com.davils.kore.core.failure.attempted
import kotlinx.coroutines.withContext
import kotlin.reflect.KClass

internal class Execution(
    private val steps: List<Step>,
    subject: Any,
    val context: Any,
    private val policy: FailurePolicy,
    private val onFailure: (Step, KClass<out Throwable>) -> Unit,
) {
    private var index: Int = 0
    private var isFinished: Boolean = false
    private var failure: PipelineResult.Failed? = null

    var subject: Any = subject
        private set

    suspend fun proceed() {
        while (isRunning()) {
            val step = steps[index]
            index += 1
            run(step)
        }
    }

    suspend fun proceedWith(next: Any) {
        subject = next
        proceed()
    }

    fun finish() {
        isFinished = true
    }

    fun <S : Any> resultOf(definition: PipelineDefinition<S, *>): PipelineResult<S> = failure ?: endOf(definition)

    private fun <S : Any> endOf(definition: PipelineDefinition<S, *>): PipelineResult<S> {
        val last = definition.subjectOf(subject)
        if (isFinished) return PipelineResult.Finished(last)
        return PipelineResult.Completed(last)
    }

    private fun isRunning(): Boolean = !isFinished && failure == null && index < steps.size

    private suspend fun run(step: Step) {
        if (!step.leases.acquire()) return
        try {
            val outcome = withContext(step.origin) { attempted { step.block(this@Execution, step) } }
            val cause = outcome.exceptionOrNull() ?: return
            onFailure(step, cause::class)
            if (policy == FailurePolicy.Propagate) failure = PipelineResult.Failed(step.addon, step.phase, cause::class)
        } finally {
            step.leases.release()
        }
    }
}
