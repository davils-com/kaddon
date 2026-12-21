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

package com.davils.kaddon.core.addon

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.internal.ConclusionRequest
import com.davils.kaddon.core.internal.ConclusionState
import com.davils.kaddon.core.service.Services
import com.davils.knot.failure.FailureHandler
import com.davils.knot.shutdown.Shutdown
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.trace.Tracer
import com.davils.konfetti.core.EventBus
import com.davils.kore.core.random.Entropy
import com.davils.kore.core.validation.validateOrThrow
import com.davils.kore.kheck.Logger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlin.time.Clock
import kotlin.time.TimeSource

/**
 * The context of a running addon: everything it may use while it starts and runs. An addon takes all it needs from
 * here and from its dependencies, and from nowhere else; no addon reaches another one by a global, a static or a side
 * channel.
 *
 * Thread-safe. Every value is shared by all addons of the host, except [id], [scope], [logger], [settings] and
 * [services], which belong to the addon.
 *
 * @since 1.0.0
 */
public interface AddonContext {
    /**
     * The identity of the host.
     *
     * @since 1.0.0
     */
    public val host: HostIdentity

    /**
     * The id of the addon.
     *
     * @since 1.0.0
     */
    public val id: AddonId

    /**
     * The scope of the addon, with a supervisor of its own below the scope of the host: every coroutine the addon
     * keeps running belongs here. A failure in it is reported to [failures], published as
     * [AddonEvent.Failed] and marks the addon [AddonState.Failed] until it [recovered]; it never reaches the scope of
     * the host. The scope is cancelled once the addon stopped.
     *
     * @since 1.0.0
     */
    public val scope: CoroutineScope

    /**
     * The dispatcher the host was given, for the work of the addon.
     *
     * @since 1.0.0
     */
    public val dispatcher: CoroutineDispatcher

    /**
     * The event bus of the host.
     *
     * @since 1.0.0
     */
    public val events: EventBus

    /**
     * The meters of the host.
     *
     * @since 1.0.0
     */
    public val meters: MeterRegistry

    /**
     * The tracer of the host.
     *
     * @since 1.0.0
     */
    public val tracer: Tracer

    /**
     * The clock of the host, for every wall-clock time.
     *
     * @since 1.0.0
     */
    public val clock: Clock

    /**
     * The time source of the host, for every duration and deadline.
     *
     * @since 1.0.0
     */
    public val timeSource: TimeSource.WithComparableMarks

    /**
     * The secure randomness of the host.
     *
     * @since 1.0.0
     */
    public val entropy: Entropy

    /**
     * The coordinated shutdown of the host. An addon declares its tasks with [AddonSetup.shutdown] instead of
     * registering them here, so that they leave with it.
     *
     * @since 1.0.0
     */
    public val shutdown: Shutdown

    /**
     * The failure handler of the host, for failures the addon catches and wants reported.
     *
     * @since 1.0.0
     */
    public val failures: FailureHandler

    /**
     * The logger of the addon, named `kaddon.addon.<id>` below the logger of the host.
     *
     * @since 1.0.0
     */
    public val logger: Logger

    /**
     * Every addon of the host: which are there and the instance of every one that started.
     *
     * @since 1.0.0
     */
    public val addons: AddonLookup

    /**
     * The settings the application hands this addon.
     *
     * @since 1.0.0
     */
    public val settings: Settings

    /**
     * The services of the host this addon holds the capabilities of; least-authority API exposure, not a sandbox.
     *
     * @since 1.0.0
     */
    public val services: Services

    /**
     * Moves this addon from [AddonState.Failed] back to [AddonState.Running] once it repaired what failed in its
     * [scope], such as a connection it lost and established again.
     *
     * Nothing changes and the result is `false` unless this addon is [AddonState.Failed] because a coroutine in its
     * [scope] failed while it ran, and this context belongs to its current run. A failed start is final, and a
     * running, stopping, stopped or unloaded addon stays as it is; no other addon is ever touched. On success the
     * host publishes [AddonEvent.Recovered], counts the addon as running in its meters, hands its instance out
     * through [AddonLookup.running] and [AddonLookup.isRunning] again and runs its health checks in
     * [com.davils.kaddon.core.Host.health] instead of reporting it as degraded.
     *
     * The host cannot tell whether the cause of the failure is gone; an addon calls this only once it can serve
     * again. Thread-safe: of concurrent calls for one failure, exactly one returns `true`.
     *
     * @return whether the addon moved from [AddonState.Failed] to [AddonState.Running].
     * @since 1.0.0
     */
    public fun recovered(): Boolean

    /**
     * Concludes the start of the host from the start of this addon: the start of this addon counts as successful, but
     * no later addon starts and the work after the start runs for no addon. The host stops every addon that started,
     * this one included, in the reverse order of their start, releases their origins and ends its start with
     * [com.davils.kaddon.core.HostOutcome.Concluded] instead of a failure, so that an application can end without
     * running its jobs, its interface or any other addon, such as a second instance that handed its arguments to the
     * running one.
     *
     * The conclusion takes effect only once the start returns: when the start throws, runs out of time or the shutdown
     * tasks of the addon are refused after it concluded, the host fails as it does without the conclusion. A call
     * that is refused throws before it changes anything, so an addon that ignores the refusal fails its start
     * instead of letting the host run on.
     *
     * Thread-safe: of concurrent calls during one start, exactly one concludes it.
     *
     * The implementation of an interface outside Kaddon refuses every call with
     * [com.davils.kaddon.core.ViolationCodes.CONCLUDE_OUTSIDE_START].
     *
     * @param reason why the start ends, as a code of lower-case labels of letters, digits and single dashes separated
     * by dots, of at most [com.davils.kaddon.core.Limits.MAX_NAME_LENGTH] characters, such as `instance.handoff`.
     * It is shown in [com.davils.kaddon.core.HostOutcome.Concluded], in the event, the span and the log record of the
     * host, so it must name why and never carry a value, a path, an argument or a secret.
     * @throws com.davils.kore.core.validation.report.ValidationException when [reason] is not such a code, with
     * [com.davils.kaddon.core.ViolationCodes.INVALID_REASON]; when this addon does not run its start while its host
     * starts, such as after its start, in the work after the start, a stop, a health check, a listener or while it is
     * loaded into a running host, with [com.davils.kaddon.core.ViolationCodes.CONCLUDE_OUTSIDE_START]; and when it
     * concluded before, with [com.davils.kaddon.core.ViolationCodes.ALREADY_CONCLUDED]. Its report names the codes and
     * never the reason.
     * @since 1.1.0
     */
    public fun conclude(reason: String) {
        val request = ConclusionRequest(reason = reason, previous = ConclusionState.Closed)
        val _ = request.validateOrThrow(ConclusionRequest.SUBJECT)
    }
}
