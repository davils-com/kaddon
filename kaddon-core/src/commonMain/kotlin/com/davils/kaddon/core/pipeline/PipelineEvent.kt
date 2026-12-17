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

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.internal.nameOf
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey
import kotlin.reflect.KClass

/**
 * What a host publishes about the executions of its pipelines on its event bus, under [TOPIC]. An event names the
 * pipeline, the addon, the phase and the class of a cause, never a subject or the message of an exception.
 *
 * @since 1.0.0
 */
public sealed interface PipelineEvent : Event {
    /**
     * The host the event is about.
     *
     * @since 1.0.0
     */
    public val host: HostIdentity

    /**
     * The name of the pipeline.
     *
     * @since 1.0.0
     */
    public val pipeline: String

    /**
     * An interceptor failed; under [FailurePolicy.Isolate] the execution continued without it.
     *
     * @property host the host.
     * @property pipeline the name of the pipeline.
     * @property addon the addon of the interceptor.
     * @property phase the phase of the interceptor.
     * @property cause the class of what it threw.
     * @since 1.0.0
     */
    public class InterceptorFailed(
        override val host: HostIdentity,
        override val pipeline: String,
        public val addon: AddonId,
        public val phase: PipelinePhase,
        public val cause: KClass<out Throwable>,
    ) : PipelineEvent {
        private val parts: List<Any> get() = listOf(host, pipeline, addon, phase, cause)

        /**
         * Compares the host, the pipeline, the addon, the phase and the cause.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is InterceptorFailed && other.parts == parts

        /**
         * Hashes the host, the pipeline, the addon, the phase and the cause.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = parts.hashCode()

        /**
         * Shows the host, the pipeline, the addon, the phase and the class of the cause.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String =
            "InterceptorFailed(host=$host, pipeline=$pipeline, addon=$addon, phase=$phase, cause=${nameOf(cause)})"
    }

    /**
     * The topic of the events.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The topic `kaddon.pipeline`.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<PipelineEvent> = TopicKey("kaddon.pipeline")
    }
}
