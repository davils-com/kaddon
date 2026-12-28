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

import com.davils.kaddon.core.addon.AddonEvent
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.extension.ExtensionEvent
import com.davils.kaddon.core.fixture.BASE
import com.davils.kaddon.core.fixture.Base
import com.davils.kaddon.core.fixture.CallPhase
import com.davils.kaddon.core.fixture.Calls
import com.davils.kaddon.core.fixture.Greetings
import com.davils.kaddon.core.fixture.Ping
import com.davils.kaddon.core.fixture.RecordingOrigin
import com.davils.kaddon.core.fixture.Trail
import com.davils.kaddon.core.fixture.checkEquality
import com.davils.kaddon.core.fixture.plugin
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.pipeline.PipelineResult
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.testHost
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.milliseconds

private const val PLUGIN: String = "test.plugin"
private const val NESTED: String = "test.nested"
private const val LISTENER: String = "test.listener"
private const val SLOW: String = "test.slow"
private const val UNCLEAN: String = "test.unclean"
private const val UNLOADING: Int = 3
private const val EVENTS: Int = 6
private const val REQUEST: String = "request"

private val Plugin = plugin(PLUGIN, Base)
private val Nested = plugin(NESTED, Plugin)

private fun listener(received: MutableStateFlow<List<String>>) = createAddon<String>(id = LISTENER) {
    subscribe(Ping.TOPIC) { envelope -> received.update { texts -> texts + envelope.payload.text } }
    shutdown { _ ->
        release { task("$LISTENER.release") { action { received.update { texts -> texts + LISTENER } } } }
    }
    start { LISTENER }
}

private fun slow(entered: CompletableDeferred<Unit>, gate: CompletableDeferred<Unit>) = createAddon<String>(id = SLOW) {
    intercept(Calls, CallPhase) { _ ->
        entered.complete(Unit)
        gate.await()
        context.mark(SLOW)
    }
    start { SLOW }
}

private val Unclean = createAddon<String>(id = UNCLEAN) {
    start { UNCLEAN }
    stop { _ -> error("broken stop") }
}

private fun reportOf(
    addons: List<AddonId> = emptyList(),
    unclean: List<AddonId> = emptyList(),
    retained: Int = 0,
    undrained: List<AddonId> = emptyList(),
): UnloadReport = UnloadReport(addons = addons, unclean = unclean, retained = retained, undrained = undrained)

class HostUnloadTest : FunSpec({
    context("an unload") {
        test("stops the addon, withdraws all it brought and releases its origin") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val addons = recorderOf(scope, bus, AddonEvent.TOPIC)
                val extensions = recorderOf(scope, bus, ExtensionEvent.TOPIC)
                val logger = RecordingLogger()
                val origin = RecordingOrigin()
                val received = MutableStateFlow<List<String>>(emptyList())
                val host = testHost(scope) {
                    telemetry { events = bus }
                    this.logger = logger
                    install(Base)
                    install(Plugin, origin)
                    install(listener(received))
                }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                val handle = host.handles.value.first { found -> found.id == AddonId(PLUGIN) }
                val outcome = host.unload(AddonId(PLUGIN))
                outcome.failureOrNull() shouldBe null
                val report = outcome.getOrNull()
                report shouldBe reportOf(addons = listOf(AddonId(PLUGIN)))
                report?.isClean shouldBe true
                handle.state.value shouldBe AddonState.Unloaded
                host.addons.installed shouldBe listOf(AddonId(BASE), AddonId(LISTENER))
                host.addons.find(Plugin) shouldBe null
                val board = checkNotNull(host.addons.find(Base))
                board.names shouldBe emptyList()
                val trail = Trail()
                board.calls.execute(REQUEST, trail) shouldBe PipelineResult.Completed(REQUEST)
                trail.marks.value shouldBe emptyList()
                origin.released.value shouldBe 1
                val removed = extensions.awaitCount(1).single().payload
                removed shouldBe ExtensionEvent.Removed(host.identity, Greetings.name, AddonId(PLUGIN))
                val events = addons.awaitCount(EVENTS).map { envelope -> envelope.payload }
                events.takeLast(UNLOADING) shouldBe listOf(
                    AddonEvent.Stopping(host.identity, AddonId(PLUGIN)),
                    AddonEvent.Stopped(host.identity, AddonId(PLUGIN), true),
                    AddonEvent.Unloaded(host.identity, AddonId(PLUGIN)),
                )
                host.unload(AddonId(LISTENER)).getOrNull()?.addons shouldBe listOf(AddonId(LISTENER))
                bus[Ping.TOPIC].publish(Ping("after"))
                received.value shouldBe emptyList()
                logger.records.any { record -> record.message == "An addon was unloaded" } shouldBe true
                host.stop()
                received.value shouldBe emptyList()
                origin.released.value shouldBe 1
            }
        }

        test("withdraws the points and pipelines of the addon that declares them") {
            withScope { scope ->
                val host = testHost(scope) { install(Base) }
                host.start()
                val board = checkNotNull(host.addons.find(Base))
                host.unload(AddonId(BASE)).getOrNull()?.addons shouldBe listOf(AddonId(BASE))
                board.calls.execute(REQUEST, Trail()) shouldBe PipelineResult.Unavailable
                board.names shouldBe emptyList()
                host.stop()
            }
        }

        test("refuses an addon that others require unless it cascades") {
            withScope { scope ->
                val logger = RecordingLogger()
                val host = testHost(scope) {
                    this.logger = logger
                    install(Base)
                    install(Plugin)
                    install(Nested)
                }
                host.start()
                val refused = host.unload(AddonId(BASE)).failureOrNull()
                refused shouldBe UnloadFailure.HasDependents(
                    addon = AddonId(BASE),
                    dependents = listOf(AddonId(PLUGIN), AddonId(NESTED)),
                )
                val absent = AddonId("test.absent")
                host.unload(absent).failureOrNull() shouldBe UnloadFailure.NotLoaded(absent)
                val report = host.unload(AddonId(BASE), UnloadPolicy.Cascade).getOrNull()
                report?.addons shouldBe listOf(AddonId(NESTED), AddonId(PLUGIN), AddonId(BASE))
                host.addons.installed shouldBe emptyList()
                logger.records.any { record -> record.message == "An addon could not be unloaded" } shouldBe true
                host.stop()
            }
        }

        test("waits for the executions that run its interceptors and refuses when they do not end in time") {
            withScope { scope ->
                val entered = CompletableDeferred<Unit>()
                val gate = CompletableDeferred<Unit>()
                val host = testHost(scope) {
                    timeouts { drain = 50.milliseconds }
                    install(Base)
                    install(slow(entered, gate))
                }
                host.start()
                val board = checkNotNull(host.addons.find(Base))
                val running = scope.async { board.calls.execute(REQUEST, Trail()) }
                entered.await()
                host.unload(AddonId(SLOW)).failureOrNull() shouldBe UnloadFailure.Busy(AddonId(SLOW))
                val cascaded = host.unload(AddonId(BASE), UnloadPolicy.Cascade)
                cascaded.failureOrNull() shouldBe UnloadFailure.Busy(AddonId(BASE))
                host.addons.isRunning(Base) shouldBe true
                gate.complete(Unit)
                running.await() shouldBe PipelineResult.Completed(REQUEST)
                val trail = Trail()
                board.calls.execute(REQUEST, trail) shouldBe PipelineResult.Completed(REQUEST)
                trail.marks.value shouldBe listOf(SLOW)
                host.unload(AddonId(SLOW)).getOrNull()?.addons shouldBe listOf(AddonId(SLOW))
                host.stop()
            }
        }

        test("reports an addon that does not stop cleanly") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(Unclean)
                }
                host.start()
                val report = host.unload(AddonId(UNCLEAN)).getOrNull()
                report?.unclean shouldBe listOf(AddonId(UNCLEAN))
                report?.isClean shouldBe false
                host.stop()
            }
        }
    }

    context("the values of an unload") {
        test("are equal by their content and show ids only") {
            val report = reportOf(addons = listOf(AddonId(BASE)))
            checkEquality(
                report,
                reportOf(addons = listOf(AddonId(BASE))),
                reportOf(),
                reportOf(addons = listOf(AddonId(BASE)), unclean = listOf(AddonId(BASE))),
                reportOf(addons = listOf(AddonId(BASE)), retained = 1),
                reportOf(addons = listOf(AddonId(BASE)), undrained = listOf(AddonId(BASE))),
            )
            report.toString() shouldBe "UnloadReport(addons=[$BASE], unclean=[], retained=0, undrained=[])"
            report.isClean shouldBe true
            reportOf(retained = 1).isClean shouldBe false
            reportOf(undrained = listOf(AddonId(BASE))).isClean shouldBe false
            checkEquality(
                UnloadFailure.NotLoaded(AddonId(BASE)),
                UnloadFailure.NotLoaded(AddonId(BASE)),
                UnloadFailure.NotLoaded(AddonId(PLUGIN)),
            )
            UnloadFailure.NotLoaded(AddonId(BASE)).toString() shouldBe "NotLoaded(addon=$BASE)"
            val dependents = UnloadFailure.HasDependents(AddonId(BASE), listOf(AddonId(PLUGIN)))
            checkEquality(
                dependents,
                UnloadFailure.HasDependents(AddonId(BASE), listOf(AddonId(PLUGIN))),
                UnloadFailure.HasDependents(AddonId(PLUGIN), listOf(AddonId(PLUGIN))),
                UnloadFailure.HasDependents(AddonId(BASE), emptyList()),
            )
            dependents.toString() shouldBe "HasDependents(addon=$BASE, dependents=[$PLUGIN])"
            checkEquality(
                UnloadFailure.Busy(AddonId(BASE)),
                UnloadFailure.Busy(AddonId(BASE)),
                UnloadFailure.Busy(AddonId(PLUGIN)),
            )
            UnloadFailure.Busy(AddonId(BASE)).toString() shouldBe "Busy(addon=$BASE)"
            UnloadFailure.NotRunning.toString() shouldBe "NotRunning"
            UnloadFailure.Reentrant.toString() shouldBe "Reentrant"
            UnloadPolicy.entries shouldBe listOf(UnloadPolicy.Refuse, UnloadPolicy.Cascade)
        }
    }
})
