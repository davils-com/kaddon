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

/**
 * One execution of a pipeline as one interceptor sees it, in the manner of Ktor: the interceptor reads the [subject],
 * lets the interceptors after it run with [proceed] or [proceedWith], or ends the execution with [finish]. When an
 * interceptor returns without either, the execution continues with the next one.
 *
 * Not thread-safe: a call is used only by its interceptor while the interceptor runs.
 *
 * @param S the subject.
 * @param X the context.
 * @since 1.0.0
 */
public interface PipelineCall<S : Any, X : Any> {
    /**
     * The context of the execution, as its caller passed it.
     *
     * @since 1.0.0
     */
    public val context: X

    /**
     * The subject now.
     *
     * @since 1.0.0
     */
    public val subject: S

    /**
     * The phase of the interceptor.
     *
     * @since 1.0.0
     */
    public val phase: PipelinePhase

    /**
     * The addon of the interceptor.
     *
     * @since 1.0.0
     */
    public val addon: AddonId

    /**
     * Runs the interceptors after this one and returns once they ran.
     *
     * @since 1.0.0
     */
    public suspend fun proceed()

    /**
     * Replaces the subject with [subject] and runs the interceptors after this one.
     *
     * @param subject the new subject.
     * @since 1.0.0
     */
    public suspend fun proceedWith(subject: S)

    /**
     * Ends the execution once this interceptor returns; the interceptors after it do not run, and the execution
     * returns [PipelineResult.Finished].
     *
     * @since 1.0.0
     */
    public fun finish()
}
