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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.internal.PipelineRuntime
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * A pipeline as the addon that declared it holds it, from [com.davils.kaddon.core.addon.AddonSetup.declare].
 *
 * [execute] runs the interceptors of every running addon in the order of their phases, then in the order the addons
 * start, then in the order an addon declared them. Every interceptor runs contained, within the origin of its addon
 * and while its addon runs: an addon that is stopping or unloading is skipped, and unloading it waits until the
 * executions that run its interceptors ended. An interceptor that fails is handled by the
 * [PipelineDefinition.failurePolicy]; a cancellation always reaches the caller.
 *
 * Thread-safe: executions may run concurrently.
 *
 * @param S the subject.
 * @param X the context.
 * @property definition the definition of the pipeline.
 * @property owner the addon that declared it.
 * @since 1.0.0
 */
@OptIn(ExperimentalAtomicApi::class)
public class Pipeline<S : Any, X : Any> internal constructor(
    public val definition: PipelineDefinition<S, X>,
    public val owner: AddonId,
) {
    private val runtime: AtomicReference<PipelineRuntime?> = AtomicReference(null)

    internal fun bind(bound: PipelineRuntime?) {
        runtime.store(bound)
    }

    /**
     * Runs [subject] through the interceptors of the pipeline.
     *
     * @param subject the subject the first interceptor sees.
     * @param context the context every interceptor sees.
     * @return how the execution ended: [PipelineResult.Unavailable] while [owner] does not run and
     *   [PipelineResult.TooDeep] when executions are nested deeper than
     *   [com.davils.kaddon.core.Limits.MAX_PIPELINE_DEPTH].
     * @since 1.0.0
     */
    public suspend fun execute(subject: S, context: X): PipelineResult<S> {
        val bound = runtime.load() ?: return PipelineResult.Unavailable
        return bound.execute(definition = definition, subject = subject, context = context)
    }

    /**
     * Shows the name of the pipeline and its owner.
     *
     * @return the pipeline as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Pipeline(${definition.name}, owner=$owner)"
}
