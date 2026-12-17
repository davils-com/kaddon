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

import com.davils.kaddon.core.pipeline.PipelineResult
import com.davils.kollect.core.trace.Span
import com.davils.kollect.core.trace.SpanOutcome
import kotlin.reflect.KClass
import kotlin.time.Duration

internal class PipelineTelemetry(private val environment: Environment) {
    suspend fun <S : Any> traced(pipeline: String, block: suspend () -> PipelineResult<S>): PipelineResult<S> {
        val span = environment.telemetry.tracer.start(EXECUTE_SPAN)
        span.attribute(key = PIPELINE_ATTRIBUTE, value = pipeline)
        val mark = environment.telemetry.timeSource.markNow()
        var isFailed = true
        try {
            val result = block()
            isFailed = result is PipelineResult.Failed
            return result
        } finally {
            concluded(pipeline = pipeline, span = span, elapsed = mark.elapsedNow(), isFailed = isFailed)
        }
    }

    private fun concluded(pipeline: String, span: Span, elapsed: Duration, isFailed: Boolean) {
        val outcome = FAILED.takeIf { isFailed } ?: OK
        environment.hostMeters.executed(pipeline = pipeline, outcome = outcome, elapsed = elapsed)
        span.end(SpanOutcome.Error.takeIf { isFailed } ?: SpanOutcome.Ok)
    }

    fun failed(pipeline: String, step: Step, cause: KClass<out Throwable>) {
        environment.interceptorFailed(pipeline = pipeline, step = step, cause = cause)
    }

    private companion object {
        private const val EXECUTE_SPAN: String = "kaddon.pipeline.execute"
        private const val PIPELINE_ATTRIBUTE: String = "kaddon.pipeline"
        private const val FAILED: String = "failed"
        private const val OK: String = "ok"
    }
}
