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

/**
 * Creates the definition of a pipeline whose subjects are of [S] and whose context is of [X].
 * ```
 * val Calls = pipelineDefinition<Request, CallContext>(name = "server.calls") {
 *     phase(Setup)
 *     phase(Call)
 *     failurePolicy = FailurePolicy.Isolate
 * }
 * ```
 *
 * @param S the subject; its class is recorded and every subject is checked against it.
 * @param X the context; its class is recorded and every context is checked against it.
 * @param name the name of the pipeline: lower-case labels of letters, digits and single dashes, separated by dots, of
 *   at most [com.davils.kaddon.core.Limits.MAX_NAME_LENGTH] characters.
 * @param block describes the pipeline.
 * @return the definition.
 * @throws com.davils.kore.core.validation.report.ValidationException when the name or the phases are not valid.
 * @since 1.0.0
 */
public inline fun <reified S : Any, reified X : Any> pipelineDefinition(
    name: String,
    block: PipelineDefinitionBuilder<S, X>.() -> Unit,
): PipelineDefinition<S, X> {
    val builder = PipelineDefinitionBuilder(name = name, subjectType = S::class, contextType = X::class)
    builder.block()
    return builder.build()
}
