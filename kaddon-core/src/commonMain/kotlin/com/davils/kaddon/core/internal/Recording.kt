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

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonContext
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonLookup
import com.davils.kaddon.core.addon.AddonSetup
import com.davils.kaddon.core.addon.Dependency
import com.davils.kaddon.core.extension.Extension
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
import com.davils.kore.core.concurrency.OnceFlag
import com.davils.kore.core.validation.Validatable
import kotlin.reflect.KClass

internal class Recording<C : Validatable, I : Any>(
    override val configuration: C,
    override val host: HostIdentity,
    override val id: AddonId,
) : AddonSetup<C, I> {
    private val sealed: OnceFlag = OnceFlag()
    private var count: Int = 0

    var isOverflowing: Boolean = false
        private set

    val needs: MutableList<Need> = mutableListOf()
    val bindings: MutableList<Binding> = mutableListOf()
    val subscriptions: MutableList<Subscription<*>> = mutableListOf()
    val points: MutableList<DeclaredPoint<*>> = mutableListOf()
    val handovers: MutableList<Handover<*, I>> = mutableListOf()
    val contributions: MutableList<Contribution<*>> = mutableListOf()
    val pipelines: MutableList<Pipeline<*, *>> = mutableListOf()
    val interceptions: MutableList<Interception<*, *>> = mutableListOf()
    val capabilities: MutableSet<Capability> = linkedSetOf()
    val checks: MutableList<suspend AddonContext.(I) -> HealthStatus> = mutableListOf()
    val shutdowns: MutableList<ShutdownPlanBuilder<*>.(I) -> Unit> = mutableListOf()
    val starts: MutableList<suspend AddonContext.() -> I> = mutableListOf()
    val afterStarts: MutableList<suspend AddonContext.() -> Unit> = mutableListOf()
    val stops: MutableList<suspend AddonContext.(I) -> Unit> = mutableListOf()

    fun seal() {
        val _ = sealed.trySet()
    }

    override fun <D : Any> requires(addon: Addon<*, *, D>): Dependency<D> =
        required(addon.id) { lookup -> lookup.find(addon) }

    override fun <D : Any> requires(id: AddonId, type: KClass<D>): Dependency<D> =
        required(id) { lookup -> lookup.find(id, type) }

    override fun <D : Any> optional(addon: Addon<*, *, D>): Dependency<D?> {
        val slot = LiveSlot(addon)
        if (isAdmitted()) bindings += Binding(bind = slot::bind, clear = slot::clear)
        return slot
    }

    override fun <T : Any> declare(point: ExtensionPoint<T>): Extensions<T> {
        val declared = DeclaredPoint(point)
        if (isAdmitted()) points += declared
        return declared.view
    }

    override fun <T : Any> declare(
        point: ExtensionPoint<T>,
        drain: suspend AddonContext.(instance: I, extensions: List<Extension<T>>) -> Unit,
        resume: suspend AddonContext.(instance: I, extensions: List<Extension<T>>) -> Unit,
    ): Extensions<T> {
        val declared = DeclaredPoint(point)
        if (!isAdmitted()) return declared.view
        points += declared
        handovers += Handover(point = declared, drain = drain, resume = resume)
        return declared.view
    }

    override fun <T : Any> extend(point: ExtensionPoint<T>, value: T, order: Int) {
        val key = point.keyOf(value)
        val length = key?.length ?: 0
        require(length <= Limits.MAX_KEY_LENGTH) { KEY_TOO_LONG }
        if (!isAdmitted()) return
        val sequence = contributions.size
        contributions += Contribution(
            point = point,
            addon = id,
            value = value,
            order = order,
            key = key,
            sequence = sequence,
        )
    }

    override fun <S : Any, X : Any> declare(pipeline: PipelineDefinition<S, X>): Pipeline<S, X> {
        val declared = Pipeline(definition = pipeline, owner = id)
        if (isAdmitted()) pipelines += declared
        return declared
    }

    override fun <S : Any, X : Any> intercept(
        pipeline: PipelineDefinition<S, X>,
        phase: PipelinePhase,
        interceptor: suspend PipelineCall<S, X>.(subject: S) -> Unit,
    ) {
        require(phase in pipeline.phases) { UNKNOWN_PHASE }
        if (!isAdmitted()) return
        val sequence = interceptions.size
        interceptions += Interception(
            definition = pipeline,
            phase = phase,
            addon = id,
            sequence = sequence,
            interceptor = interceptor,
        )
    }

    override fun health(check: suspend AddonContext.(instance: I) -> HealthStatus) {
        if (isAdmitted()) checks += check
    }

    override fun uses(capability: Capability) {
        if (isAdmitted()) capabilities += capability
    }

    override fun <T : Event> subscribe(topic: TopicKey<T>, handler: suspend (Envelope<T>) -> Unit) {
        if (isAdmitted()) subscriptions += Subscription(topic, handler)
    }

    override fun shutdown(block: ShutdownPlanBuilder<*>.(instance: I) -> Unit) {
        if (isAdmitted()) shutdowns += block
    }

    override fun start(block: suspend AddonContext.() -> I) {
        if (isAdmitted()) starts += block
    }

    override fun started(block: suspend AddonContext.() -> Unit) {
        if (isAdmitted()) afterStarts += block
    }

    override fun stop(block: suspend AddonContext.(instance: I) -> Unit) {
        if (isAdmitted()) stops += block
    }

    override fun toString(): String = "AddonSetup($id)"

    private fun <D : Any> required(target: AddonId, resolve: (AddonLookup) -> D?): Dependency<D> {
        val slot = Slot(target, resolve)
        if (!isAdmitted()) return slot
        needs += Need(target)
        bindings += Binding(bind = slot::bind, clear = slot::clear)
        return slot
    }

    private fun isAdmitted(): Boolean {
        check(!sealed.isSet) { SEALED }
        if (count >= Limits.MAX_DECLARATIONS) {
            isOverflowing = true
            return false
        }
        count += 1
        return true
    }

    private companion object {
        private const val SEALED: String = "An addon declares only while its setup runs"
        private const val UNKNOWN_PHASE: String = "A pipeline is intercepted in a phase it does not declare"
        private const val KEY_TOO_LONG: String = "The key of an extension is longer than its limit"
    }
}
