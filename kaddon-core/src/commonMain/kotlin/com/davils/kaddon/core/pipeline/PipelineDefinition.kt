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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.core.pipeline

import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.internal.DOTTED_NAME
import com.davils.kaddon.core.internal.DOTTED_NAME_MESSAGE
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.reflect.KClass
import kotlin.reflect.safeCast

/**
 * The definition of an interceptor pipeline in the manner of Ktor: its name, its phases in the order they run, the
 * classes of its subject and its context and what it does when an interceptor fails. Made with [pipelineDefinition]
 * and usually held in a top-level value that the declaring and the intercepting addons share.
 *
 * A pipeline is known by its [name]; an interceptor of a pipeline with the same name but other classes or phases is
 * refused. Immutable and thread-safe.
 *
 * @param S the subject that flows through the pipeline.
 * @param X the context every interceptor sees.
 * @property name the name of the pipeline, lower-case labels separated by dots.
 * @property subjectType the class of the subject.
 * @property contextType the class of the context.
 * @property failurePolicy what an execution does when an interceptor fails.
 * @since 1.0.0
 */
public class PipelineDefinition<S : Any, X : Any> internal constructor(
    public val name: String,
    phases: List<PipelinePhase>,
    public val subjectType: KClass<S>,
    public val contextType: KClass<X>,
    public val failurePolicy: FailurePolicy,
) : Validatable {
    /**
     * The phases, in the order they run.
     *
     * @since 1.0.0
     */
    public val phases: List<PipelinePhase> = phases.immutableList()

    internal fun subjectOf(value: Any): S = checkNotNull(subjectType.safeCast(value)) { WRONG_SUBJECT }

    internal fun contextOf(value: Any): X = checkNotNull(contextType.safeCast(value)) { WRONG_CONTEXT }

    internal fun fits(other: PipelineDefinition<*, *>): Boolean =
        subjectType == other.subjectType && contextType == other.contextType && phases == other.phases

    override fun ValidationScope.validate() {
        if (!DOTTED_NAME.matches(name)) fail(::name, DOTTED_NAME_MESSAGE, ViolationCodes.INVALID_NAME)
        val isDistinct = phases.toSet().size == phases.size
        if (phases.size in 1..Limits.MAX_PHASES && isDistinct) return
        fail(::phases, PHASES_MESSAGE, ViolationCodes.INVALID_PHASES)
    }

    /**
     * Shows the name and the phases.
     *
     * @return the definition as text.
     * @since 1.0.0
     */
    override fun toString(): String = "PipelineDefinition($name, phases=$phases)"

    private companion object {
        private const val PHASES_MESSAGE: String =
            "must be between 1 and ${Limits.MAX_PHASES} distinct phases"
        private const val WRONG_SUBJECT: String = "The subject of a pipeline is of another class than it declares"
        private const val WRONG_CONTEXT: String = "The context of a pipeline is of another class than it declares"
    }
}
