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
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.validation.Validatable
import kotlin.reflect.KClass

/**
 * The setup of an addon: what it needs and offers and how it starts and stops. The setup runs once, when the addon is
 * installed or loaded, before anything starts, contained and within the origin of the addon; it only declares and
 * never does work. Reaching another addon during the setup, such as calling [Dependency.get], fails the setup, and so
 * does a declaration after the setup ran.
 *
 * Every problem the setups reveal, a missing dependency, a cycle, a missing or a second [start] or more than
 * [com.davils.kaddon.core.Limits.MAX_DECLARATIONS] declarations, is reported at once, and nothing starts. Not
 * thread-safe: a setup is used only while it runs.
 *
 * @param C the validated configuration of the addon.
 * @param I the instance the addon provides.
 * @since 1.0.0
 */
@DavilsDsl
public interface AddonSetup<C : Validatable, I : Any> {
    /**
     * The configuration the addon was installed with, already validated.
     *
     * @since 1.0.0
     */
    public val configuration: C

    /**
     * The identity of the host the addon is installed in.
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
     * Declares that this addon needs [addon]: it starts after it, the host refuses it without it, and unloading
     * [addon] unloads or refuses this addon first.
     *
     * @param D the instance of the needed addon.
     * @param addon the needed addon.
     * @return its instance, available from [start] on.
     * @since 1.0.0
     */
    public fun <D : Any> requires(addon: Addon<*, *, D>): Dependency<D>

    /**
     * Declares that this addon needs the addon [id], whose instance is of [type], for an addon whose value is not
     * shared, such as one loaded from an archive. It orders and refuses as the other [requires]; the instance is
     * checked against [type] when this addon starts, and the start fails when it is of another class.
     *
     * @param D the type of the instance.
     * @param id the id of the needed addon.
     * @param type the class its instance must be of.
     * @return its instance, available from [start] on.
     * @since 1.0.0
     */
    public fun <D : Any> requires(id: AddonId, type: KClass<D>): Dependency<D>

    /**
     * Declares that this addon uses [addon] when it runs. It creates no order: the dependency hands out the instance
     * [addon] has at the moment it is asked, or null when it does not run.
     *
     * @param D the instance of the used addon.
     * @param addon the used addon.
     * @return its instance, from [start] on, or null.
     * @since 1.0.0
     */
    public fun <D : Any> optional(addon: Addon<*, *, D>): Dependency<D?>

    /**
     * Declares the extension [point], which other addons extend with [extend]. A host refuses a second addon that
     * declares a point of the same name.
     *
     * @param T the values of the extensions.
     * @param point the point.
     * @return the live view of its extensions, filled once the host was built.
     * @since 1.0.0
     */
    public fun <T : Any> declare(point: ExtensionPoint<T>): Extensions<T>

    /**
     * Declares the extension [point] as the other [declare] and lets this addon let go of extensions before they leave
     * the point of a running host, such as a server that refuses new calls of the routes of an addon and finishes the
     * running ones.
     * ```
     * val routes = declare(
     *     point = Routes,
     *     drain = { server, leaving -> server.drain(leaving) },
     *     resume = { server, staying -> server.resume(staying) },
     * )
     * ```
     *
     * [drain] runs before an unload or a reload stops the first addon, while every addon it stops still runs with its
     * extensions, interceptors, services and scope, and the change waits for it. It runs once per point and change,
     * with all extensions that leave: those of the addon and, for [com.davils.kaddon.core.UnloadPolicy.Cascade], of the
     * addons that require it, and every extension of the point when this addon leaves itself. A point none of them
     * extends is not drained. The points are drained one after another, those of the addon that started last first and
     * the points of one addon in the order it declared them. A loaded addon whose work after the start fails is drained
     * too; one whose start fails never ran, so its extensions disappear without a drain.
     *
     * A drain is always followed by one of two things: the extensions leave [Extensions.values], or [resume] runs with
     * the same extensions because they stay. That happens when the change ends with
     * [com.davils.kaddon.core.UnloadFailure.Busy] or its caller is cancelled before the first addon stops. [resume]
     * runs in the reverse order, after the interceptors take part again, and also for a [drain] that failed or did not
     * end. After a reload the point holds the extensions of the new addon, or again those of the old one; as
     * [Extensions.values] conflates, a collector may see no change when they are equal to the drained ones, so an
     * addon must not take their absence from it as the end of a drain.
     *
     * Both run contained, on the dispatcher of the host, within the origin of this addon and each within
     * [com.davils.kaddon.core.Timeouts.drain]. A [drain] that fails or does not end in time never keeps an addon
     * loaded: it is logged and reported in [com.davils.kaddon.core.UnloadReport.undrained], and the change goes on. A
     * [resume] that fails or does not end in time is logged. Both run within the change, so a change of the host from
     * within them is refused as reentrant, and work a drain waits for must not wait for a change of the host itself.
     *
     * Neither runs when the host stops or its start fails or is concluded: nothing leaves a point then, and an addon
     * drains in the drain phase of its [shutdown] tasks instead.
     *
     * The implementation of this interface outside Kaddon refuses every call.
     *
     * @param T the values of the extensions.
     * @param point the point.
     * @param drain lets go of the extensions that leave, with the context and the instance of this addon; it returns
     *   once nothing uses them any more.
     * @param resume takes the extensions up again that stay, with the context and the instance of this addon.
     * @return the live view of its extensions, filled once the host was built.
     * @throws UnsupportedOperationException when an implementation outside Kaddon does not support it.
     * @since 1.2.0
     */
    public fun <T : Any> declare(
        point: ExtensionPoint<T>,
        drain: suspend AddonContext.(instance: I, extensions: List<Extension<T>>) -> Unit,
        resume: suspend AddonContext.(instance: I, extensions: List<Extension<T>>) -> Unit,
    ): Extensions<T> = throw UnsupportedOperationException("This setup does not support the drain of a point")

    /**
     * Extends [point] with [value]. The host refuses the addon when [point] takes no further extension, another
     * extension has the same key, or the point has values of another class; a host that is built also refuses it when
     * no addon declares [point], while a loaded addon waits for it. The key of the point is derived from [value] at
     * once, and a failure of it or a key longer than [com.davils.kaddon.core.Limits.MAX_KEY_LENGTH] fails the setup.
     *
     * @param T the values of the extensions.
     * @param point the point.
     * @param value the value, visible to the addon that declares the point.
     * @param order where the extension goes among the others; lower orders come first, `0` by default.
     * @throws IllegalArgumentException when the key is longer than its limit.
     * @since 1.0.0
     */
    public fun <T : Any> extend(point: ExtensionPoint<T>, value: T, order: Int = 0)

    /**
     * Declares the interceptor [pipeline], which this addon and others intercept with [intercept]. A host refuses a
     * second addon that declares a pipeline of the same name.
     *
     * @param S the subject.
     * @param X the context.
     * @param pipeline the definition of the pipeline.
     * @return the pipeline, which executes while this addon runs.
     * @since 1.0.0
     */
    public fun <S : Any, X : Any> declare(pipeline: PipelineDefinition<S, X>): Pipeline<S, X>

    /**
     * Intercepts [pipeline] in [phase] with [interceptor], which runs while this addon runs. The host refuses the addon
     * when the pipeline would run more interceptors than its limit or declares other classes or phases; a host that is
     * built also refuses it when no addon declares [pipeline], while a loaded addon waits for it.
     *
     * @param S the subject.
     * @param X the context.
     * @param pipeline the definition of the pipeline.
     * @param phase the phase, one of the phases of [pipeline].
     * @param interceptor runs with the call and the subject; it is code of the addon and runs contained.
     * @throws IllegalArgumentException when [pipeline] does not declare [phase].
     * @since 1.0.0
     */
    public fun <S : Any, X : Any> intercept(
        pipeline: PipelineDefinition<S, X>,
        phase: PipelinePhase,
        interceptor: suspend PipelineCall<S, X>.(subject: S) -> Unit,
    )

    /**
     * Declares a check of the health of this addon, which [com.davils.kaddon.core.Host.health] runs while the addon
     * runs, contained, within the origin of the addon and within the health timeout of the host. A check that fails or
     * does not end in time reports [HealthStatus.Down]; of several checks the worst status counts.
     *
     * @param check reports the health, with the instance of the addon.
     * @since 1.0.0
     */
    public fun health(check: suspend AddonContext.(instance: I) -> HealthStatus)

    /**
     * Declares that this addon uses [capability], so that [AddonContext.services] may hand it the services that need
     * it when the grant policy of the host grants it too. A capability that is not declared is never handed out.
     *
     * @param capability the capability.
     * @since 1.0.0
     */
    public fun uses(capability: Capability)

    /**
     * Consumes the events of [topic] on the event bus of the host while this addon runs: the topic is declared with
     * the defaults of the bus when it does not exist yet, and the consumer is attached when the addon started and
     * detached with its scope. [handler] runs contained and within the origin of the addon; a failure of it is
     * handled by the failure policy of the consumer.
     *
     * @param T the type of the events.
     * @param topic the topic.
     * @param handler handles one event.
     * @since 1.0.0
     */
    public fun <T : Event> subscribe(topic: TopicKey<T>, handler: suspend (Envelope<T>) -> Unit)

    /**
     * Adds tasks of this addon to the coordinated shutdown of the host, registered when the addon started, with the
     * instance its start returned, and unregistered when it is unloaded. The phases of Knot order the shutdown:
     * announce, drain, stop, release and flush. Task names are unique within a host; by convention they start with the
     * id of the addon.
     *
     * @param block the tasks, in the phases of Knot, with the instance of the addon.
     * @since 1.0.0
     */
    public fun shutdown(block: ShutdownPlanBuilder<*>.(instance: I) -> Unit)

    /**
     * Declares how the addon starts: [block] runs once, after every addon this one requires started, on the
     * dispatcher of the host, contained, within the origin of the addon and within
     * [com.davils.kaddon.core.Timeouts.start], and returns the instance the addon provides. A failure of [block] fails
     * the start of the host or the load of the addon. Exactly one start is required.
     *
     * @param block the start, with the context of the addon.
     * @since 1.0.0
     */
    public fun start(block: suspend AddonContext.() -> I)

    /**
     * Declares work that runs once every addon of the host started, or once this addon started when it is loaded
     * into a running host, within [com.davils.kaddon.core.Timeouts.started], such as reading the instances of every
     * other addon. A failure of [block] fails the start as a failure of [start] does.
     *
     * @param block the work, with the context of the addon.
     * @since 1.0.0
     */
    public fun started(block: suspend AddonContext.() -> Unit)

    /**
     * Declares how the addon stops: [block] runs once, when the addon is unloaded or the host stops, after the points
     * it extends and the pipelines it takes part in drained and while its extensions are still visible, contained,
     * within the origin of the addon and within [com.davils.kaddon.core.Timeouts.stop]. A failure of [block] is
     * reported; the addon is withdrawn anyway.
     *
     * @param block the stop, with the context and the instance of the addon.
     * @since 1.0.0
     */
    public fun stop(block: suspend AddonContext.(instance: I) -> Unit)
}
