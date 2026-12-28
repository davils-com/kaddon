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

package com.davils.kaddon.core.fixture

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonContext
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonSetup
import com.davils.kaddon.core.addon.Dependency
import com.davils.kaddon.core.addon.Unconfigured
import com.davils.kaddon.core.extension.ExtensionPoint
import com.davils.kaddon.core.extension.Extensions
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.core.pipeline.Pipeline
import com.davils.kaddon.core.pipeline.PipelineCall
import com.davils.kaddon.core.pipeline.PipelineDefinition
import com.davils.kaddon.core.pipeline.PipelinePhase
import com.davils.kaddon.core.service.Capability
import com.davils.knot.shutdown.ShutdownPlanBuilder
import com.davils.konfetti.core.Envelope
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey
import kotlin.reflect.KClass

internal class ForeignSetup(private val setup: AddonSetup<Unconfigured, String>) : AddonSetup<Unconfigured, String> {
    override val configuration: Unconfigured get() = setup.configuration
    override val host: HostIdentity get() = setup.host
    override val id: AddonId get() = setup.id

    override fun <D : Any> requires(addon: Addon<*, *, D>): Dependency<D> = setup.requires(addon)

    override fun <D : Any> requires(id: AddonId, type: KClass<D>): Dependency<D> = setup.requires(id, type)

    override fun <D : Any> optional(addon: Addon<*, *, D>): Dependency<D?> = setup.optional(addon)

    override fun <T : Any> declare(point: ExtensionPoint<T>): Extensions<T> = setup.declare(point)

    override fun <T : Any> extend(point: ExtensionPoint<T>, value: T, order: Int) {
        setup.extend(point, value, order)
    }

    override fun <S : Any, X : Any> declare(pipeline: PipelineDefinition<S, X>): Pipeline<S, X> =
        setup.declare(pipeline)

    override fun <S : Any, X : Any> intercept(
        pipeline: PipelineDefinition<S, X>,
        phase: PipelinePhase,
        interceptor: suspend PipelineCall<S, X>.(subject: S) -> Unit,
    ) {
        setup.intercept(pipeline, phase, interceptor)
    }

    override fun health(check: suspend AddonContext.(instance: String) -> HealthStatus) {
        setup.health(check)
    }

    override fun uses(capability: Capability) {
        setup.uses(capability)
    }

    override fun <T : Event> subscribe(topic: TopicKey<T>, handler: suspend (Envelope<T>) -> Unit) {
        setup.subscribe(topic, handler)
    }

    override fun shutdown(block: ShutdownPlanBuilder<*>.(instance: String) -> Unit) {
        setup.shutdown(block)
    }

    override fun start(block: suspend AddonContext.() -> String) {
        setup.start(block)
    }

    override fun started(block: suspend AddonContext.() -> Unit) {
        setup.started(block)
    }

    override fun stop(block: suspend AddonContext.(instance: String) -> Unit) {
        setup.stop(block)
    }
}
