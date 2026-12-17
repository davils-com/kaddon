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

import com.davils.kaddon.core.HostConfiguration
import com.davils.kaddon.core.HostEvent
import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.HostLimits
import com.davils.kaddon.core.Telemetry
import com.davils.kaddon.core.Timeouts
import com.davils.kaddon.core.addon.AddonEvent
import com.davils.kaddon.core.addon.SettingsProvider
import com.davils.kaddon.core.extension.ExtensionEvent
import com.davils.kaddon.core.pipeline.PipelineEvent
import com.davils.kaddon.core.service.GrantPolicy
import com.davils.kaddon.core.service.ServiceEvent
import com.davils.knot.failure.FailureHandler
import com.davils.knot.failure.failures
import com.davils.knot.shutdown.Shutdown
import com.davils.knot.shutdown.shutdown
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.meterRegistry
import com.davils.konfetti.core.EventBus
import com.davils.konfetti.core.eventBus
import com.davils.konfetti.core.publish.Emitter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlin.reflect.KClass

internal class Environment(
    configuration: HostConfiguration,
    scope: CoroutineScope,
    val dispatcher: CoroutineDispatcher,
) {
    val scope: CoroutineScope = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
    val identity: HostIdentity = configuration.identity
    val telemetry: Telemetry = configuration.telemetry
    val timeouts: Timeouts = configuration.timeouts
    val limits: HostLimits = configuration.limits
    val settings: SettingsProvider = configuration.settings
    val grants: GrantPolicy = configuration.grants
    val services: Map<String, Offered<*>> = configuration.services.associateBy { offered -> offered.name }
    val log: HostLog = HostLog(root = configuration.logger, identity = identity)
    val isOwningEvents: Boolean = telemetry.events == null
    val isOwningFailures: Boolean = telemetry.failures == null

    val events: EventBus = telemetry.events ?: eventBus(this.scope)

    val meters: MeterRegistry =
        telemetry.meters ?: meterRegistry(clock = telemetry.clock, timeSource = telemetry.timeSource)

    val shutdown: Shutdown = configuration.shutdown ?: shutdown(this.scope) {
        name = identity.name
        events = this@Environment.events
        meters = this@Environment.meters
        tracer = telemetry.tracer
        clock = telemetry.clock
        timeSource = telemetry.timeSource
        logging { logger = configuration.logger }
    }

    val failures: FailureHandler = telemetry.failures ?: failures(this.scope) {
        events = this@Environment.events
        meters = this@Environment.meters
        tracer = telemetry.tracer
        clock = telemetry.clock
        shutdown = this@Environment.shutdown
        logging { logger = configuration.logger }
    }

    val hostEvents: Emitter<HostEvent> = Emitter(events, HostEvent.TOPIC)

    val addonEvents: Emitter<AddonEvent> = Emitter(events, AddonEvent.TOPIC)

    val topology: Topology = Topology(configuration.order)

    val lookup: Lookup = Lookup(topology)

    val pipelineEvents: Emitter<PipelineEvent> = Emitter(events, PipelineEvent.TOPIC)

    val serviceEvents: Emitter<ServiceEvent> = Emitter(events, ServiceEvent.TOPIC)

    val extensionEvents: Emitter<ExtensionEvent> = Emitter(events, ExtensionEvent.TOPIC)

    val hostMeters: HostMeters = HostMeters(registry = meters, host = identity.name)

    private val pipelineTelemetry: PipelineTelemetry = PipelineTelemetry(this)

    init {
        topology.members.forEach(::observe)
        val _ = publish(removed = emptyList())
        observeStates()
    }

    fun observe(member: Member<*, *>) {
        member.observe(::observeStates)
    }

    fun refresh(removed: List<Member<*, *>>) {
        val changes = publish(removed)
        changes.forEach { change -> val _ = extensionEvents.emit { eventOf(change) } }
    }

    fun interceptorFailed(pipeline: String, step: Step, cause: KClass<out Throwable>) {
        hostMeters.interceptorFailed(pipeline)
        val _ = pipelineEvents.emit {
            PipelineEvent.InterceptorFailed(
                host = identity,
                pipeline = pipeline,
                addon = step.addon,
                phase = step.phase,
                cause = cause,
            )
        }
        log.interceptorFailed(pipeline = pipeline, id = step.addon, cause = cause)
    }

    private fun publish(removed: List<Member<*, *>>): List<ExtensionChange> {
        val members = topology.members
        publishPipelines(members = members, removed = removed, telemetry = pipelineTelemetry)
        val changes = publishExtensions(members = members, removed = removed)
        val points = (removed + members).flatMap { member -> member.recording.points }
        points.forEach { point -> hostMeters.extensions(point = point.name, count = point.size) }
        return changes
    }

    private fun observeStates() {
        val counts = topology.members.groupingBy { member -> member.state }.eachCount()
        hostMeters.states(counts)
    }

    private fun eventOf(change: ExtensionChange): ExtensionEvent {
        if (change.isAdded) return ExtensionEvent.Added(host = identity, point = change.point, addon = change.addon)
        return ExtensionEvent.Removed(host = identity, point = change.point, addon = change.addon)
    }
}
