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

package com.davils.kaddon.core

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonHandle
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonLookup
import com.davils.kaddon.core.addon.AddonOrigin
import com.davils.kaddon.core.addon.AddonSetup
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.health.AddonHealth
import com.davils.kaddon.core.health.HealthReport
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.core.internal.Changes
import com.davils.kaddon.core.internal.Changing
import com.davils.kaddon.core.internal.Environment
import com.davils.kaddon.core.internal.Launching
import com.davils.kaddon.core.internal.Lifecycle
import com.davils.kaddon.core.internal.Member
import com.davils.knot.failure.FailureHandler
import com.davils.knot.failure.failures
import com.davils.knot.shutdown.Shutdown
import com.davils.knot.shutdown.ShutdownReason
import com.davils.knot.shutdown.eventBus
import com.davils.knot.shutdown.report.ShutdownReport
import com.davils.kollect.core.MeterRegistry
import com.davils.konfetti.core.EventBus
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.validation.Validatable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * A host of addons, as [kaddon] describes it.
 *
 * The installed addons start one after another in the order of their dependencies, each on the dispatcher of the
 * host, within [Timeouts.start], contained and with a scope of its own whose failures stay with the addon: a coroutine
 * of an addon that fails is reported to [failures], published as [com.davils.kaddon.core.addon.AddonEvent.Failed],
 * logged and marks the addon failed, and the host keeps running. Once every addon started, the work every addon
 * declared with [com.davils.kaddon.core.addon.AddonSetup.started] runs within [Timeouts.started], and the host is
 * [HostState.Running]. When a start fails or runs out of time, every addon that already started is stopped again in
 * the reverse order, and the host is [HostState.Failed]. When an addon concludes the start from its own start through
 * [com.davils.kaddon.core.addon.AddonContext.conclude], no later addon starts, the work after the start runs for no
 * addon, every addon that started is stopped again in the reverse order, and the host is [HostState.Stopped] with
 * [HostOutcome.Concluded]; that is no failure.
 *
 * The coordinated [shutdown] stops the host in the phases of Knot: it announces the stop, stops every addon in the
 * reverse order of their start, each within [Timeouts.stop], cancels their scopes, drains and closes the event bus
 * and the failure handler the host created and finally releases the origin of every addon.
 *
 * Thread-safe. Every change of the addons, a start, a load, an unload, a reload and the stop of the addons, runs one
 * after another; reading the addons never waits for a change. A callback of an addon never changes the addons of its
 * own host directly: it launches the change in its scope instead.
 *
 * @since 1.0.0
 */
public class Host internal constructor(
    configuration: HostConfiguration,
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher,
) {
    private val environment: Environment = Environment(configuration, scope, dispatcher)
    private val lifecycle: Lifecycle = Lifecycle(environment)
    private val changes: Changes = Changes(environment = environment, lifecycle = lifecycle)
    private val launching: Launching = Launching(environment = environment, lifecycle = lifecycle)
    private val lock: Mutex = Mutex()
    private val stateFlow: MutableStateFlow<HostState> = MutableStateFlow(HostState.Created)

    /**
     * The identity of the host.
     *
     * @since 1.0.0
     */
    public val identity: HostIdentity = environment.identity

    /**
     * The state of the host.
     *
     * @since 1.0.0
     */
    public val state: StateFlow<HostState> = stateFlow.asStateFlow()

    /**
     * The event bus of the host: the one [TelemetryBuilder.events] names, or one the host created and closes in its
     * shutdown.
     *
     * @since 1.0.0
     */
    public val events: EventBus = environment.events

    /**
     * The scope of the host: a child of the scope [kaddon] was given, with a supervisor job of its own. The scopes of
     * the addons are children of it, and tools built on the host, such as a loader of addon archives, run their own
     * work in it instead of starting threads. Cancelling it cancels every addon of the host; only the owner of the
     * scope [kaddon] was given should end it, by cancelling that scope.
     *
     * @since 1.0.0
     */
    public val scope: CoroutineScope = environment.scope

    /**
     * The time source of the host, as [TelemetryBuilder.timeSource] names it, for every duration the host and the
     * tools built on it measure.
     *
     * @since 1.0.0
     */
    public val timeSource: TimeSource.WithComparableMarks = environment.telemetry.timeSource

    /**
     * The meters of the host: the registry [TelemetryBuilder.meters] names, or one of its own.
     *
     * @since 1.0.0
     */
    public val meters: MeterRegistry = environment.meters

    /**
     * The coordinated shutdown of the host: the one [HostBuilder.shutdown] names, or one of its own. The host never
     * installs it in the process; that is left to the caller.
     *
     * @since 1.0.0
     */
    public val shutdown: Shutdown = environment.shutdown

    /**
     * The failure handler of the host, to which every failure of a coroutine of an addon is reported: the one
     * [TelemetryBuilder.failures] names, or one the host created, which shuts the host down on a fatal failure and is
     * drained and closed in its shutdown.
     *
     * @since 1.0.0
     */
    public val failures: FailureHandler = environment.failures

    /**
     * The addons of the host, as the addons see each other.
     *
     * @since 1.0.0
     */
    public val addons: AddonLookup = environment.lookup

    /**
     * The handles of the addons of the host, in the order they start; it changes with every load and unload.
     *
     * @since 1.0.0
     */
    public val handles: StateFlow<List<AddonHandle>> = environment.topology.handles

    init {
        val name = "kaddon.${identity.name}"
        val registration = shutdown.register {
            announce { task("$name.announce") { action { announce() } } }
            stop {
                task("$name.stop") {
                    timeout = shutdown.configuration.gracePeriod
                    action { retireAll() }
                }
            }
            flush {
                task("$name.finish") {
                    timeout = shutdown.configuration.gracePeriod
                    action { finish() }
                }
            }
            if (environment.isOwningEvents) eventBus(bus = environment.events, name = "$name.events")
            if (environment.isOwningFailures) failures(handler = environment.failures, name = "$name.failures")
        }
        val _ = registration.getOrThrow()
    }

    /**
     * Starts every installed addon, as the description of this class explains.
     *
     * When the caller is cancelled during the start, every addon that already started is stopped again, the host is
     * [HostState.Failed] and the cancellation is rethrown.
     *
     * The success tells two endings apart: [HostOutcome.Running] once the host runs, and [HostOutcome.Concluded] once
     * an addon concluded the start and every addon that had started was stopped again. A caller that only checks for a
     * failure must still look at the success before it waits for the host or starts its own work: a concluded host
     * does not run. Before 1.1.0 the success held [Unit].
     *
     * @return how the host started, or why it did not.
     * @since 1.0.0
     */
    public suspend fun start(): Outcome<HostOutcome, StartFailure> {
        val refusal = refusalOf()
        if (refusal != null) return Outcome.Failure(refusal)
        return locked { launchContained() }
    }

    /**
     * Loads [addon] into the running host and starts it: its configuration is built with [configure] and validated,
     * its setup runs within [origin], and it is checked against the addons of the host as [kaddon] checks them,
     * except that extensions and interceptors of points and pipelines no addon declares yet wait for them. Its
     * extensions and interceptors take part from then on; the addons it requires must run.
     *
     * The host owns [origin] from this call on: it releases it when the load fails and after the addon is unloaded.
     * Changes of the host run one after another; a call from within a start, a stop or another change fails with
     * [LoadFailure.Reentrant] instead of waiting for itself.
     *
     * @param B the builder of the configuration.
     * @param C the configuration.
     * @param I the instance of the addon.
     * @param addon the addon.
     * @param origin where the addon comes from; a new origin for every load.
     * @param configure configures the addon.
     * @return the handle of the running addon, or why it was not loaded.
     * @since 1.0.0
     */
    public suspend fun <B : ValidatingBuilder<C>, C : Validatable, I : Any> load(
        addon: Addon<B, C, I>,
        origin: AddonOrigin = AddonOrigin.Code,
        configure: B.() -> Unit = {},
    ): Outcome<AddonHandle, LoadFailure> = changing(
        reentrant = { changes.refuse(id = addon.id, origin = origin, failure = LoadFailure.Reentrant) },
        notRunning = { changes.refuse(id = addon.id, origin = origin, failure = LoadFailure.NotRunning) },
    ) { changes.load(addon = addon, origin = origin, configure = configure) }

    /**
     * Unloads the addon [id] from the running host. First every addon that declared a point with a drain lets go of the
     * extensions that leave it, as [AddonSetup.declare] describes, while the addon still runs with all it brought. Then
     * new pipeline executions skip its interceptors; once the executions that run them ended, within the drain timeout
     * of the host, it is stopped as on a shutdown, its interceptors, extensions, points, pipelines, subscriptions,
     * services and shutdown tasks are withdrawn, its scope is cancelled and finally its origin is released. When the
     * executions do not end in time, nothing is unloaded and the drained points resume.
     *
     * The addons that require it are refused or unloaded first, as [policy] says. Changes of the host run one after
     * another; a call from within a start, a stop or another change fails with [UnloadFailure.Reentrant].
     *
     * When the caller is cancelled before the first addon stops, nothing is unloaded, the interceptors take part again,
     * the drained points resume and the cancellation is rethrown. From then on the unload runs to its end, whether the
     * caller is cancelled or not, so an addon is never left half unloaded; every step of it is bounded by the timeouts
     * of the host.
     *
     * @param id the addon.
     * @param policy what happens to the addons that require it.
     * @return what was unloaded, or why nothing was.
     * @since 1.0.0
     */
    public suspend fun unload(
        id: AddonId,
        policy: UnloadPolicy = UnloadPolicy.Refuse,
    ): Outcome<UnloadReport, UnloadFailure> = changing(
        reentrant = { changes.refuse(id = id, failure = UnloadFailure.Reentrant) },
        notRunning = { changes.refuse(id = id, failure = UnloadFailure.NotRunning) },
    ) { changes.unload(id = id, policy = policy) }

    /**
     * Replaces the loaded addon with the id of [addon] by a new load of [addon], as one change of the host: the old
     * addon is unloaded as [unload] does with [UnloadPolicy.Refuse], so an addon that others require is not reloaded,
     * and [addon] is loaded as [load] does. When the new addon fails to load, the old one is loaded again from its
     * addon value, configuration and origin and the failure is returned; its origin is released only once the new
     * addon runs.
     *
     * A cancellation of the caller takes effect as in [unload]: before the old addon stops, nothing is reloaded, and
     * from then on the change runs to its end, so either the new addon runs or the old one was loaded again.
     *
     * @param B the builder of the configuration.
     * @param C the configuration.
     * @param I the instance of the addon.
     * @param addon the addon.
     * @param origin where the new addon comes from; never the origin of the old one.
     * @param configure configures the addon.
     * @return the handle of the new addon, or why it was not loaded.
     * @since 1.0.0
     */
    public suspend fun <B : ValidatingBuilder<C>, C : Validatable, I : Any> reload(
        addon: Addon<B, C, I>,
        origin: AddonOrigin = AddonOrigin.Code,
        configure: B.() -> Unit = {},
    ): Outcome<AddonHandle, LoadFailure> = changing(
        reentrant = { changes.refuse(id = addon.id, origin = origin, failure = LoadFailure.Reentrant) },
        notRunning = { changes.refuse(id = addon.id, origin = origin, failure = LoadFailure.NotRunning) },
    ) { changes.reload(addon = addon, origin = origin, configure = configure) }

    /**
     * Shuts the host down through its coordinated [shutdown] and waits until the shutdown ended. A second call waits
     * for the same shutdown.
     *
     * @param reason why the host stops.
     * @return the report of the shutdown.
     * @since 1.0.0
     */
    public suspend fun stop(reason: ShutdownReason = ShutdownReason.Requested()): ShutdownReport =
        shutdown.initiate(reason)

    /**
     * Checks the health of every addon concurrently, as [AddonSetup.health] describes, and reports it with the health
     * of the host. It takes no lock and waits at most the health timeout of the host.
     *
     * @return the report.
     * @since 1.0.0
     */
    public suspend fun health(): HealthReport {
        val members = environment.topology.members
        val addons = coroutineScope {
            members.map { member -> async { lifecycle.health(member) } }.awaitAll()
        }
        val contributions = addons.map { health -> health.contribution() }
        val worst = contributions.maxOrNull() ?: HealthStatus.Up
        val status = worst.takeIf { stateFlow.value == HostState.Running } ?: HealthStatus.Down
        return HealthReport(status = status, addons = addons)
    }

    /**
     * Shows the identity and the state of the host.
     *
     * @return the host as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Host($identity, ${stateFlow.value})"

    private suspend fun <T> changing(
        reentrant: suspend () -> T,
        notRunning: suspend () -> T,
        block: suspend () -> T,
    ): T {
        if (Changing.isActive()) return reentrant()
        return locked { runningOr(notRunning = notRunning, block = block) }
    }

    private suspend fun <T> runningOr(notRunning: suspend () -> T, block: suspend () -> T): T {
        val isRunning = stateFlow.value == HostState.Running && !shutdown.isStarted
        if (!isRunning) return notRunning()
        return block()
    }

    private suspend fun <T> locked(block: suspend () -> T): T = lock.withLock { withContext(Changing()) { block() } }

    private fun refusalOf(): StartFailure? {
        if (shutdown.isStarted) return StartFailure.ShuttingDown
        val isFirst = stateFlow.compareAndSet(expect = HostState.Created, update = HostState.Starting)
        return StartFailure.AlreadyStarted.takeUnless { isFirst }
    }

    private suspend fun launchContained(): Outcome<HostOutcome, StartFailure> {
        var isLaunched = false
        try {
            val outcome = launch()
            isLaunched = true
            return outcome
        } finally {
            settle(isLaunched)
        }
    }

    private fun settle(isLaunched: Boolean) {
        if (isLaunched) return
        withdrawAll()
        stateFlow.value = HostState.Failed
    }

    private suspend fun launch(): Outcome<HostOutcome, StartFailure> {
        val mark = environment.telemetry.timeSource.markNow()
        val members = environment.topology.members
        val outcome = launching.launch(members)
        when (outcome) {
            is Outcome.Failure -> failed(members = members, failure = outcome.failure)
            is Outcome.Success -> settled(members = members, ending = outcome.value, elapsed = mark.elapsedNow())
        }
        return outcome
    }

    private suspend fun failed(members: List<Member<*, *>>, failure: StartFailure) {
        unwind(members = members, state = HostState.Failed)
        val _ = environment.hostEvents.emit { HostEvent.StartFailed(identity, failure) }
        environment.log.startFailed(failure)
    }

    private suspend fun settled(members: List<Member<*, *>>, ending: HostOutcome, elapsed: Duration) {
        when (ending) {
            HostOutcome.Running -> running(members = members, elapsed = elapsed)
            is HostOutcome.Concluded -> concluded(members = members, concluded = ending)
        }
    }

    private fun running(members: List<Member<*, *>>, elapsed: Duration) {
        stateFlow.value = HostState.Running
        val ids = members.map { member -> member.id }
        val _ = environment.hostEvents.emit { HostEvent.Started(identity, ids) }
        environment.log.started(addons = ids.size, elapsed = elapsed)
    }

    private suspend fun concluded(members: List<Member<*, *>>, concluded: HostOutcome.Concluded) {
        unwind(members = members, state = HostState.Stopped)
        val event = HostEvent.Concluded(host = identity, addon = concluded.addon, reason = concluded.reason)
        val _ = environment.hostEvents.emit { event }
        environment.log.concluded(id = concluded.addon, reason = concluded.reason)
    }

    private suspend fun unwind(members: List<Member<*, *>>, state: HostState) {
        retire(isUnload = true)
        members.asReversed().forEach { member -> lifecycle.release(member) }
        stateFlow.value = state
    }

    private suspend fun retire(isUnload: Boolean) {
        val members = environment.topology.members
        members.asReversed().forEach { member ->
            val _ = lifecycle.retire(member = member, isUnload = isUnload)
        }
    }

    private fun withdrawAll() {
        val members = environment.topology.members
        members.asReversed().forEach(lifecycle::withdraw)
    }

    private fun announce() {
        val isRunning = stateFlow.compareAndSet(expect = HostState.Running, update = HostState.Stopping)
        if (!isRunning) return
        val _ = environment.hostEvents.emit { HostEvent.Stopping(identity) }
        environment.log.stopping()
    }

    private suspend fun retireAll() {
        locked { retire(isUnload = false) }
    }

    private suspend fun finish() {
        locked {
            val members = environment.topology.members
            members.asReversed().forEach { member -> lifecycle.release(member) }
            stateFlow.update { current -> current.takeIf { found -> found == HostState.Failed } ?: STOPPED }
            val _ = environment.hostEvents.emit { HostEvent.Stopped(identity) }
            environment.log.stopped()
        }
    }

    private companion object {
        private val STOPPED: HostState = HostState.Stopped

        private fun AddonHealth.contribution(): HealthStatus {
            if (state == AddonState.Failed) return HealthStatus.Degraded
            return status
        }
    }
}
