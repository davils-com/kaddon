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

import com.davils.kaddon.core.StartFailure
import com.davils.kaddon.core.StartPhase
import com.davils.kaddon.core.addon.AddonContext
import com.davils.kaddon.core.addon.AddonEvent
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonOrigin
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.addon.Settings
import com.davils.kaddon.core.health.AddonHealth
import com.davils.kaddon.core.health.HealthStatus
import com.davils.knot.failure.FailureOrigin
import com.davils.knot.shutdown.ShutdownRegistration
import com.davils.kollect.core.trace.Span
import com.davils.kollect.core.trace.SpanOutcome
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.failure.isolated
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration

internal class Lifecycle(private val environment: Environment) {
    suspend fun start(member: Member<*, *>, conclusion: Conclusion = Conclusion(isAllowed = false)): StartFailure? {
        val span = environment.telemetry.tracer.start(START_SPAN)
        span.attribute(key = ADDON_ATTRIBUTE, value = member.id.value)
        val mark = environment.telemetry.timeSource.markNow()
        var isStarted = false
        try {
            val failure = starting(member, conclusion)
            isStarted = failure == null
            return failure
        } finally {
            concluded(span = span, elapsed = mark.elapsedNow(), isStarted = isStarted, conclusion = conclusion)
        }
    }

    private fun concluded(span: Span, elapsed: Duration, isStarted: Boolean, conclusion: Conclusion) {
        environment.hostMeters.started(isStarted = isStarted, elapsed = elapsed)
        val reason = conclusion.reason?.takeIf { _ -> isStarted }
        if (reason != null) {
            span.attribute(key = CONCLUDED_ATTRIBUTE, value = true.toString())
            span.attribute(key = REASON_ATTRIBUTE, value = reason)
        }
        span.end(SpanOutcome.Ok.takeIf { isStarted } ?: SpanOutcome.Error)
    }

    private suspend fun starting(member: Member<*, *>, conclusion: Conclusion): StartFailure? {
        member.moveTo(AddonState.Starting)
        val settings = isolated { environment.settings.settingsOf(member.id) }
        val cause = settings.exceptionOrNull()
        if (cause != null) return fail(member, StartFailure.AddonFailed(member.id, cause::class))
        val failure = launch(member = member, settings = settings.getOrThrow(), conclusion = conclusion)
        if (failure == null) running(member)
        return failure
    }

    suspend fun started(member: Member<*, *>): StartFailure? {
        val activity = checkNotNull(member.active) { NOT_STARTED }
        return timed(member, StartPhase.Started, environment.timeouts.started) { member.started(activity.context) }
    }

    suspend fun retire(member: Member<*, *>, isUnload: Boolean): Retired? {
        val activity = member.active ?: return null
        val mark = environment.telemetry.timeSource.markNow()
        member.moveTo(AddonState.Stopping)
        val _ = member.leases.close()
        val _ = environment.addonEvents.emit { AddonEvent.Stopping(environment.identity, member.id) }
        val isClean = stopOf(member, activity.context)
        member.withdraw()
        if (isUnload) unregister(activity.registration)
        val retained = cancel(activity.job)
        member.moveTo(AddonState.Stopped)
        environment.hostMeters.stopped(isClean = isClean, elapsed = mark.elapsedNow())
        val _ = environment.addonEvents.emit { AddonEvent.Stopped(environment.identity, member.id, isClean) }
        environment.log.addonStopped(id = member.id, isClean = isClean, retained = retained)
        return Retired(id = member.id, isClean = isClean, retained = retained)
    }

    suspend fun release(member: Member<*, *>) {
        if (!member.claimRelease()) return
        release(id = member.id, origin = member.origin, context = member.originContext)
    }

    suspend fun release(id: AddonId, origin: AddonOrigin, context: CoroutineContext) {
        val outcome = withTimeoutOrNull(environment.timeouts.stop) {
            withContext(context) { attempted { origin.release() } }
        }
        val cause = outcome?.exceptionOrNull()
        if (outcome != null && cause == null) return
        environment.log.releaseFailed(id, cause?.let { found -> found::class })
    }

    suspend fun health(member: Member<*, *>): AddonHealth {
        val state = member.state
        val activity = member.active?.takeIf { state == AddonState.Running }
        val status = activity?.let { found -> checked(member, found) }
        return AddonHealth(addon = member.id, status = status ?: HealthStatus.Down, state = state)
    }

    fun recover(member: Member<*, *>, context: AddonContext): Boolean {
        if (!member.recover(context)) return false
        val _ = environment.addonEvents.emit { AddonEvent.Recovered(environment.identity, member.id) }
        environment.log.addonRecovered(member.id)
        return true
    }

    fun withdraw(member: Member<*, *>) {
        val withdrawn = member.withdraw() ?: return
        unregister(withdrawn.registration)
        withdrawn.job.cancel()
    }

    private suspend fun launch(member: Member<*, *>, settings: Settings, conclusion: Conclusion): StartFailure? {
        val job = SupervisorJob(environment.scope.coroutineContext[Job])
        val logger = environment.log.addonLogger(member.id)
        val context = MemberContext(
            environment = environment,
            id = member.id,
            scope = scopeOf(member, job),
            logger = logger,
            settings = settings,
            services = ServiceAccess(environment = environment, id = member.id, uses = member.recording.capabilities),
            recovery = { asking -> recover(member, asking) },
            conclusion = conclusion,
        )
        val failure = timed(member, StartPhase.Start, environment.timeouts.start) {
            member.bind(environment.lookup)
            startWithin(member = member, context = context, conclusion = conclusion)
        } ?: activate(member, job, context)
        return failure?.let { found -> abort(member, job, found) }
    }

    private suspend fun startWithin(member: Member<*, *>, context: MemberContext, conclusion: Conclusion) {
        try {
            member.start(context)
        } finally {
            conclusion.close()
        }
    }

    private fun running(member: Member<*, *>) {
        member.moveTo(AddonState.Running)
        member.leases.open()
        val _ = environment.addonEvents.emit { AddonEvent.Started(environment.identity, member.id) }
        environment.log.addonStarted(member.id)
    }

    private fun abort(member: Member<*, *>, job: Job, failure: StartFailure): StartFailure {
        job.cancel()
        withdraw(member)
        return fail(member, failure)
    }

    private fun fail(member: Member<*, *>, failure: StartFailure): StartFailure {
        member.moveTo(AddonState.Failed)
        val _ = environment.addonEvents.emit { AddonEvent.StartFailed(environment.identity, member.id) }
        return failure
    }

    private fun activate(member: Member<*, *>, job: Job, context: MemberContext): StartFailure? {
        val attached = isolated { attach(member, context) }
        val cause = attached.exceptionOrNull()
        if (cause != null) return StartFailure.AddonFailed(member.id, cause::class)
        val registration = member.register(environment.shutdown)
        member.activate(Activity(job = job, context = context, registration = registration))
        val refusal = StartFailure.ShutdownRefused(member.id)
        return refusal.takeIf { registration is ShutdownRegistration.Refused }
    }

    private fun attach(member: Member<*, *>, context: MemberContext) {
        val runner = CallbackRunner { block -> withContext(member.originContext) { block() } }
        member.recording.subscriptions.forEachIndexed { index, subscription ->
            val name = "kaddon.${environment.identity.name}.${member.id}.subscription-$index"
            val _ = subscription.attach(bus = environment.events, name = name, owner = context.scope, runner = runner)
        }
    }

    private suspend fun stopOf(member: Member<*, *>, context: MemberContext): Boolean {
        val outcome = withTimeoutOrNull(environment.timeouts.stop) {
            withContext(callbackContext(member)) { attempted { member.stop(context) } }
        }
        return outcome?.isSuccess == true
    }

    private suspend fun checked(member: Member<*, *>, activity: Activity): HealthStatus {
        val outcome = withTimeoutOrNull(environment.timeouts.health) {
            withContext(callbackContext(member)) { attempted { member.health(activity.context) } }
        }
        return outcome?.getOrNull() ?: HealthStatus.Down
    }

    private suspend fun cancel(job: Job): Int {
        job.cancel()
        val joined = withTimeoutOrNull(environment.timeouts.stop) { job.join() }
        if (joined != null) return 0
        return job.children.count()
    }

    private fun unregister(registration: ShutdownRegistration?) {
        val registered = registration as? ShutdownRegistration.Registered ?: return
        val _ = registered.unregister()
    }

    private suspend fun timed(
        member: Member<*, *>,
        phase: StartPhase,
        timeout: Duration,
        block: suspend () -> Unit,
    ): StartFailure? {
        val outcome = withTimeoutOrNull(timeout) { withContext(callbackContext(member)) { attempted { block() } } }
            ?: return StartFailure.TimedOut(addon = member.id, phase = phase, timeout = timeout)
        return outcome.exceptionOrNull()?.let { cause -> StartFailure.AddonFailed(member.id, cause::class) }
    }

    private fun callbackContext(member: Member<*, *>): CoroutineContext = environment.dispatcher + member.originContext

    private fun scopeOf(member: Member<*, *>, job: Job): CoroutineScope {
        val origin = FailureOrigin.Component(kind = ADDON_ORIGIN, name = member.id.value)
        val reporting = environment.failures.coroutineHandler(origin)
        val handler = CoroutineExceptionHandler { context, cause ->
            val _ = isolated { reporting.handleException(context, cause) }
            val _ = member.fail()
            val _ = environment.addonEvents.emit { AddonEvent.Failed(environment.identity, member.id, cause::class) }
            environment.log.addonFailed(member.id, cause::class)
        }
        val named = CoroutineName(member.id.value)
        return CoroutineScope(environment.scope.coroutineContext + member.originContext + job + named + handler)
    }

    private companion object {
        private const val ADDON_ORIGIN: String = "addon"
        private const val START_SPAN: String = "kaddon.addon.start"
        private const val ADDON_ATTRIBUTE: String = "kaddon.addon"
        private const val CONCLUDED_ATTRIBUTE: String = "kaddon.concluded"
        private const val REASON_ATTRIBUTE: String = "kaddon.reason"
        private const val NOT_STARTED: String = "The addon did not start"
    }
}
