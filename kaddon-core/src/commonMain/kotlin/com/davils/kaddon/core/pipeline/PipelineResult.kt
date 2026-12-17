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
import com.davils.kaddon.core.internal.nameOf
import kotlin.reflect.KClass

/**
 * How an execution of a pipeline ended. A result shows the addon, the phase and the class of a cause, never a subject
 * or the message of an exception.
 *
 * @param S the subject.
 * @since 1.0.0
 */
public sealed interface PipelineResult<out S : Any> {
    /**
     * Every interceptor ran.
     *
     * @param S the subject.
     * @property subject the subject at the end.
     * @since 1.0.0
     */
    public class Completed<out S : Any>(public val subject: S) : PipelineResult<S> {
        /**
         * Compares the subject.
         *
         * @param other the object to compare with.
         * @return whether [other] completed with the same subject.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Completed<*> && other.subject == subject

        /**
         * Hashes the subject.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = subject.hashCode()

        /**
         * Shows the kind of the result, never the subject.
         *
         * @return `Completed`.
         * @since 1.0.0
         */
        override fun toString(): String = "Completed"
    }

    /**
     * An interceptor ended the execution with [PipelineCall.finish].
     *
     * @param S the subject.
     * @property subject the subject at the end.
     * @since 1.0.0
     */
    public class Finished<out S : Any>(public val subject: S) : PipelineResult<S> {
        /**
         * Compares the subject.
         *
         * @param other the object to compare with.
         * @return whether [other] finished with the same subject.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Finished<*> && other.subject == subject

        /**
         * Hashes the subject.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = subject.hashCode()

        /**
         * Shows the kind of the result, never the subject.
         *
         * @return `Finished`.
         * @since 1.0.0
         */
        override fun toString(): String = "Finished"
    }

    /**
     * An interceptor failed under [FailurePolicy.Propagate].
     *
     * @property addon the addon of the interceptor.
     * @property phase the phase of the interceptor.
     * @property cause the class of what it threw.
     * @since 1.0.0
     */
    public class Failed(
        public val addon: AddonId,
        public val phase: PipelinePhase,
        public val cause: KClass<out Throwable>,
    ) : PipelineResult<Nothing> {
        /**
         * Compares the addon, the phase and the cause.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Failed && other.addon == addon && other.phase == phase && other.cause == cause

        /**
         * Hashes the addon, the phase and the cause.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, phase, cause).hashCode()

        /**
         * Shows the addon, the phase and the class of the cause.
         *
         * @return the result as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Failed(addon=$addon, phase=$phase, cause=${nameOf(cause)})"
    }

    /**
     * The execution was refused because executions were nested deeper than
     * [com.davils.kaddon.core.Limits.MAX_PIPELINE_DEPTH].
     *
     * @since 1.0.0
     */
    public object TooDeep : PipelineResult<Nothing> {
        /**
         * Shows the kind of the result.
         *
         * @return `TooDeep`.
         * @since 1.0.0
         */
        override fun toString(): String = "TooDeep"
    }

    /**
     * The execution was refused because the addon that declared the pipeline does not run.
     *
     * @since 1.0.0
     */
    public object Unavailable : PipelineResult<Nothing> {
        /**
         * Shows the kind of the result.
         *
         * @return `Unavailable`.
         * @since 1.0.0
         */
        override fun toString(): String = "Unavailable"
    }
}
