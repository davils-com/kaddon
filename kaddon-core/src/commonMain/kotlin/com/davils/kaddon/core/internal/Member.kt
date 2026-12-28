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

@file:OptIn(ExperimentalAtomicApi::class)

package com.davils.kaddon.core.internal

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonContext
import com.davils.kaddon.core.addon.AddonHandle
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonLookup
import com.davils.kaddon.core.addon.AddonOrigin
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.health.HealthStatus
import com.davils.knot.shutdown.Shutdown
import com.davils.knot.shutdown.ShutdownRegistration
import com.davils.kore.core.concurrency.OnceFlag
import com.davils.kore.core.validation.Validatable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.CoroutineContext
import kotlin.reflect.KClass
import kotlin.reflect.safeCast

internal class Member<C : Validatable, I : Any>(
    val installation: Installation<C, I>,
    val recording: Recording<C, I>,
    val failure: Throwable?,
    val originContext: CoroutineContext,
) {
    private val stateFlow: MutableStateFlow<AddonState> = MutableStateFlow(AddonState.Installed)
    private val instance: AtomicReference<I?> = AtomicReference(null)
    private val activity: AtomicReference<Activity?> = AtomicReference(null)
    private val released: OnceFlag = OnceFlag()
    private val observer: AtomicReference<() -> Unit> = AtomicReference {}

    val leases: Leases = Leases()

    val addon: Addon<*, C, I> get() = installation.addon

    val id: AddonId get() = addon.id

    val origin: AddonOrigin get() = installation.origin

    val handle: AddonHandle = AddonHandle(id = id, origin = origin, state = stateFlow.asStateFlow())

    val state: AddonState get() = stateFlow.value

    val active: Activity? get() = activity.load()

    fun observe(block: () -> Unit) {
        observer.store(block)
    }

    fun moveTo(next: AddonState) {
        stateFlow.value = next
        observer.load().invoke()
    }

    fun fail(): Boolean {
        val isFailed = stateFlow.compareAndSet(expect = AddonState.Running, update = AddonState.Failed)
        observer.load().invoke()
        return isFailed
    }

    fun recover(context: AddonContext): Boolean {
        val current = activity.load()?.context
        if (current !== context) return false
        val isRecovered = stateFlow.compareAndSet(expect = AddonState.Failed, update = AddonState.Running)
        if (isRecovered) observer.load().invoke()
        return isRecovered
    }

    fun <T : Any> instanceAs(type: KClass<T>): T? = type.safeCast(instance.load())

    fun <D : Any> instanceOf(other: Addon<*, *, D>): D? = other.instanceOf(instance.load())

    fun bind(lookup: AddonLookup) {
        recording.bindings.forEach { binding -> binding.bind(lookup) }
    }

    suspend fun start(context: AddonContext) {
        val block = recording.starts.single()
        instance.store(context.block())
    }

    suspend fun started(context: AddonContext) {
        recording.afterStarts.forEach { block -> context.block() }
    }

    suspend fun stop(context: AddonContext) {
        val current = running()
        recording.stops.forEach { block -> context.block(current) }
    }

    suspend fun health(context: AddonContext): HealthStatus {
        val current = running()
        val statuses = recording.checks.map { check -> context.check(current) }
        return statuses.maxOrNull() ?: HealthStatus.Up
    }

    fun departures(leaving: List<Member<*, *>>): List<Departure> {
        val context = active?.context ?: return emptyList()
        val current = running()
        val isOwnerLeaving = this in leaving
        val ids = leaving.map { member -> member.id }
        return recording.handovers.mapNotNull { handover ->
            handover.departure(owner = this, context = context, instance = current) { addon ->
                isOwnerLeaving || addon in ids
            }
        }
    }

    fun register(shutdown: Shutdown): ShutdownRegistration? {
        val blocks = recording.shutdowns
        if (blocks.isEmpty()) return null
        val current = running()
        return shutdown.register { blocks.forEach { block -> block(this, current) } }
    }

    fun activate(started: Activity) {
        activity.store(started)
    }

    fun withdraw(): Activity? {
        leases.close()
        instance.store(null)
        recording.bindings.forEach { binding -> binding.clear() }
        return activity.exchange(null)
    }

    fun claimRelease(): Boolean = released.trySet()

    private fun running(): I = checkNotNull(instance.load()) { NOT_RUNNING }

    override fun toString(): String = "Member($id, $state)"

    private companion object {
        private const val NOT_RUNNING: String = "The addon does not run"
    }
}
