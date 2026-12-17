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

package com.davils.kaddon.core.pipeline

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import kotlin.reflect.KClass

/**
 * Describes a [PipelineDefinition], as [pipelineDefinition] hands it out.
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @param S the subject.
 * @param X the context.
 * @since 1.0.0
 */
@DavilsDsl
public class PipelineDefinitionBuilder<S : Any, X : Any> @PublishedApi internal constructor(
    private val name: String,
    private val subjectType: KClass<S>,
    private val contextType: KClass<X>,
) : ValidatingBuilder<PipelineDefinition<S, X>>() {
    private val phases: MutableList<PipelinePhase> = mutableListOf()

    override val subject: String get() = "pipeline"

    /**
     * What an execution does when an interceptor fails; [FailurePolicy.Propagate] by default.
     *
     * @since 1.0.0
     */
    public var failurePolicy: FailurePolicy = FailurePolicy.Propagate
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Adds [phase] after the phases declared before; a pipeline has between 1 and
     * [com.davils.kaddon.core.Limits.MAX_PHASES] distinct phases.
     *
     * @param phase the phase.
     * @since 1.0.0
     */
    public fun phase(phase: PipelinePhase) {
        checkOpen()
        phases += phase
    }

    override fun assemble(): PipelineDefinition<S, X> = PipelineDefinition(
        name = name,
        phases = phases.toList(),
        subjectType = subjectType,
        contextType = contextType,
        failurePolicy = failurePolicy,
    )
}
