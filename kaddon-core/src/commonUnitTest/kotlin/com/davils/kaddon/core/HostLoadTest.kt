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
import com.davils.kaddon.core.extension.Cardinality
import com.davils.kaddon.core.extension.ExtensionEvent
import com.davils.kaddon.core.extension.extensionPoint
import com.davils.kaddon.core.fixture.BASE
import com.davils.kaddon.core.fixture.Base
import com.davils.kaddon.core.fixture.CallPhase
import com.davils.kaddon.core.fixture.Greeting
import com.davils.kaddon.core.fixture.GreetingBuilder
import com.davils.kaddon.core.fixture.Greetings
import com.davils.kaddon.core.fixture.RecordingLogger
import com.davils.kaddon.core.fixture.RecordingOrigin
import com.davils.kaddon.core.fixture.Trail
import com.davils.kaddon.core.fixture.checkEquality
import com.davils.kaddon.core.fixture.plugin
import com.davils.kaddon.core.fixture.recorderOf
import com.davils.kaddon.core.fixture.testHost
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.pipeline.PipelineResult
import com.davils.kaddon.core.pipeline.pipelineDefinition
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlin.time.Duration.Companion.milliseconds

private const val PLUGIN: String = "test.plugin"
private const val LATER: String = "test.later"
private const val GREETER: String = "test.greeter"
private const val BROKEN: String = "test.broken"
private const val LATE: String = "test.late"
private const val REQUEST: String = "request"
private const val NONE: String = "none"
private const val REFUSALS: Int = 8
private const val ADDONS: Int = 3
private const val WAITING: String = "test.waiting"
private const val FIRST_SINGLE: String = "test.first-single"
private const val SECOND_SINGLE: String = "test.second-single"

private val Plugin = plugin(PLUGIN, Base)

private val Greeter = createAddon(id = GREETER, configuration = ::GreetingBuilder) {
    start { configuration.text }
}

private val Later = extensionPoint<String>(LATER)

private val Waiting = createAddon<String>(id = WAITING) {
    extend(Later, WAITING)
    start { WAITING }
}

private val LaterOwner = createAddon<List<String>>(id = "test.later-owner") {
    val later = declare(Later)
    start { later.values.value.map { extension -> extension.value } }
}

private val Single = extensionPoint<String>("test.single") { cardinality = Cardinality.Single }

private fun singleExtender(id: String) = createAddon<String>(id = id) {
    extend(Single, id)
    start { id }
}

private val SingleOwner = createAddon<String>(id = "test.single-owner") {
    val _ = declare(Single)
    start { "single-owner" }
}

private val OtherCalls = pipelineDefinition<Int, Trail>("test.calls") { phase(CallPhase) }

private val Misfit = createAddon<String>(id = "test.misfit") {
    intercept(OtherCalls, CallPhase) { _ -> }
    start { "misfit" }
}

private val TwoStarts = createAddon<String>(id = "test.two-starts") {
    start { "one" }
    start { "two" }
}

private val BrokenSetup = createAddon<String>(id = BROKEN) {
    error("broken setup")
}

private val BrokenStart = createAddon<String>(id = BROKEN) {
    extend(Greetings, BROKEN)
    start { error("broken start") }
}

private val BrokenLate = createAddon<String>(id = LATE) {
    start { LATE }
    started { error("broken after the start") }
}

private fun reentrant(host: CompletableDeferred<Host>, failures: CompletableDeferred<List<Any?>>) =
    createAddon<String>(id = "test.reentrant") {
        start { "reentrant" }
        started {
            val running = host.await()
            val loaded = running.load(Greeter).failureOrNull()
            val reloaded = running.reload(Greeter).failureOrNull()
            val unloaded = running.unload(AddonId(BASE)).failureOrNull()
            failures.complete(listOf(loaded, reloaded, unloaded))
        }
    }

class HostLoadTest : FunSpec({
    context("a load") {
        test("starts the addon and lets it take part in the points and pipelines of the host") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val addons = recorderOf(scope, bus, AddonEvent.TOPIC)
                val extensions = recorderOf(scope, bus, ExtensionEvent.TOPIC)
                val logger = RecordingLogger()
                val origin = RecordingOrigin()
                val host = testHost(scope) {
                    telemetry { events = bus }
                    this.logger = logger
                    install(Base)
                }
                host.start()
                val handle = checkNotNull(host.load(Plugin, origin).getOrNull())
                handle.id shouldBe AddonId(PLUGIN)
                handle.state.value shouldBe AddonState.Running
                host.handles.value.map { found -> found.id } shouldBe listOf(AddonId(BASE), AddonId(PLUGIN))
                host.addons.find(Plugin) shouldBe PLUGIN
                val board = checkNotNull(host.addons.find(Base))
                board.names shouldBe listOf(PLUGIN)
                val trail = Trail()
                board.calls.execute(REQUEST, trail) shouldBe PipelineResult.Completed(REQUEST)
                trail.marks.value shouldBe listOf("$PLUGIN:$REQUEST")
                val loaded = addons.awaitCount(3).map { envelope -> envelope.payload }
                loaded.takeLast(2) shouldBe listOf(
                    AddonEvent.Loaded(host.identity, AddonId(PLUGIN)),
                    AddonEvent.Started(host.identity, AddonId(PLUGIN)),
                )
                val added = extensions.awaitCount(1).single().payload
                added shouldBe ExtensionEvent.Added(host.identity, Greetings.name, AddonId(PLUGIN))
                origin.entered.value shouldBe 1
                origin.released.value shouldBe 0
                logger.records.any { record -> record.message == "An addon was loaded" } shouldBe true
                host.stop()
                origin.released.value shouldBe 1
            }
        }

        test("lets extensions wait for a point that an addon loaded later declares") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val extensions = recorderOf(scope, bus, ExtensionEvent.TOPIC)
                val host = testHost(scope) { telemetry { events = bus } }
                host.start()
                host.load(Waiting).getOrNull()?.id shouldBe AddonId(WAITING)
                host.load(LaterOwner).getOrNull()?.id shouldBe AddonId("test.later-owner")
                host.addons.find(LaterOwner) shouldBe listOf(WAITING)
                val added = extensions.awaitCount(1).single().payload
                added shouldBe ExtensionEvent.Added(host.identity, LATER, AddonId(WAITING))
                host.stop()
            }
        }

        test("is refused before the host runs, after it stopped and from within a change of the host") {
            withScope { scope ->
                val deferred = CompletableDeferred<Host>()
                val failures = CompletableDeferred<List<Any?>>()
                val origin = RecordingOrigin()
                val host = testHost(scope) {
                    install(Base)
                    install(reentrant(deferred, failures))
                }
                deferred.complete(host)
                host.load(Greeter, origin).failureOrNull() shouldBe LoadFailure.NotRunning
                host.reload(Greeter).failureOrNull() shouldBe LoadFailure.NotRunning
                host.unload(AddonId(BASE)).failureOrNull() shouldBe UnloadFailure.NotRunning
                origin.released.value shouldBe 1
                host.start()
                failures.await() shouldBe listOf(LoadFailure.Reentrant, LoadFailure.Reentrant, UnloadFailure.Reentrant)
                host.stop()
                host.load(Greeter).failureOrNull() shouldBe LoadFailure.NotRunning
            }
        }

        test("refuses an addon that is loaded, misses a dependency, is not valid or exceeds the limit") {
            withScope { scope ->
                val origin = RecordingOrigin()
                val logger = RecordingLogger()
                val host = testHost(scope) {
                    this.logger = logger
                    limits { addons = ADDONS }
                    install(SingleOwner)
                    install(singleExtender(FIRST_SINGLE))
                }
                host.start()
                host.load(Plugin, origin).failureOrNull() shouldBe
                    LoadFailure.MissingDependency(addon = AddonId(PLUGIN), dependency = AddonId(BASE))
                origin.released.value shouldBe 1
                host.load(singleExtender(FIRST_SINGLE)).failureOrNull() shouldBe
                    LoadFailure.Duplicate(AddonId(FIRST_SINGLE))
                val blank = host.load(Greeter) { text = " " }.failureOrNull()
                codesOf(blank) shouldBe listOf(Greeting.BLANK)
                host.load(Greeter) { error("broken configuration") }.failureOrNull() shouldBe
                    LoadFailure.SetupFailed(AddonId(GREETER))
                host.load(BrokenSetup).failureOrNull() shouldBe LoadFailure.SetupFailed(AddonId(BROKEN))
                codesOf(host.load(TwoStarts).failureOrNull()) shouldBe listOf(ViolationCodes.INVALID_SETUP)
                codesOf(host.load(singleExtender(SECOND_SINGLE)).failureOrNull()) shouldBe
                    listOf(ViolationCodes.SINGLE_TAKEN)
                host.load(Base).getOrNull()?.id shouldBe AddonId(BASE)
                host.load(Greeter).failureOrNull() shouldBe LoadFailure.LimitReached(ADDONS)
                val refusals = logger.records.filter { record -> record.message == "An addon could not be loaded" }
                refusals.size shouldBe REFUSALS
                host.stop()
            }
        }

        test("refuses a point or a pipeline that loaded addons already extend otherwise") {
            withScope { scope ->
                val host = testHost(scope) { }
                host.start()
                host.load(singleExtender(FIRST_SINGLE)).getOrNull()?.id shouldBe AddonId(FIRST_SINGLE)
                host.load(singleExtender(SECOND_SINGLE)).getOrNull()?.id shouldBe AddonId(SECOND_SINGLE)
                host.load(Misfit).getOrNull()?.id shouldBe AddonId("test.misfit")
                codesOf(host.load(SingleOwner).failureOrNull()) shouldBe listOf(ViolationCodes.SINGLE_TAKEN)
                codesOf(host.load(Base).failureOrNull()) shouldBe listOf(ViolationCodes.WRONG_PIPELINE_TYPE)
                host.stop()
            }
        }

        test("withdraws an addon that does not start and releases its origin") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val extensions = recorderOf(scope, bus, ExtensionEvent.TOPIC)
                val origin = RecordingOrigin()
                val late = RecordingOrigin()
                val host = testHost(scope) {
                    telemetry { events = bus }
                    timeouts { stop = 100.milliseconds }
                    install(Base)
                }
                host.start()
                val failure = host.load(BrokenStart, origin).failureOrNull()
                failure shouldBe LoadFailure.StartFailed(
                    addon = AddonId(BROKEN),
                    failure = StartFailure.AddonFailed(AddonId(BROKEN), IllegalStateException::class),
                )
                val lateFailure = host.load(BrokenLate, late).failureOrNull()
                lateFailure shouldBe LoadFailure.StartFailed(
                    addon = AddonId(LATE),
                    failure = StartFailure.AddonFailed(AddonId(LATE), IllegalStateException::class),
                )
                host.addons.installed shouldBe listOf(AddonId(BASE))
                checkNotNull(host.addons.find(Base)).names shouldBe emptyList()
                val changes = extensions.awaitCount(2).map { envelope -> envelope.payload }
                changes shouldBe listOf(
                    ExtensionEvent.Added(host.identity, Greetings.name, AddonId(BROKEN)),
                    ExtensionEvent.Removed(host.identity, Greetings.name, AddonId(BROKEN)),
                )
                origin.released.value shouldBe 1
                late.released.value shouldBe 1
                host.stop()
                origin.released.value shouldBe 1
            }
        }
    }

    context("the failures of a load") {
        test("are equal by their content and show no value") {
            val found = withScopeResult { scope ->
                val host = testHost(scope) { }
                host.start()
                val failure = host.load(Greeter) { text = " " }.failureOrNull()
                host.stop()
                failure
            }
            val invalid = checkNotNull(found as? LoadFailure.Invalid)
            invalid.toString() shouldBe "Invalid(addon=$GREETER, errors=1)"
            checkEquality(
                invalid,
                LoadFailure.Invalid(AddonId(GREETER), invalid.report),
                LoadFailure.Invalid(AddonId(BASE), invalid.report),
            )
            checkEquality(
                LoadFailure.Duplicate(AddonId(GREETER)),
                LoadFailure.Duplicate(AddonId(GREETER)),
                LoadFailure.Duplicate(AddonId(BASE)),
            )
            LoadFailure.Duplicate(AddonId(GREETER)).toString() shouldBe "Duplicate(addon=$GREETER)"
            val missing = LoadFailure.MissingDependency(addon = AddonId(GREETER), dependency = AddonId(BASE))
            checkEquality(
                missing,
                LoadFailure.MissingDependency(addon = AddonId(GREETER), dependency = AddonId(BASE)),
                LoadFailure.MissingDependency(addon = AddonId(BASE), dependency = AddonId(BASE)),
                LoadFailure.MissingDependency(addon = AddonId(GREETER), dependency = AddonId(GREETER)),
            )
            missing.toString() shouldBe "MissingDependency(addon=$GREETER, dependency=$BASE)"
            checkEquality(LoadFailure.LimitReached(1), LoadFailure.LimitReached(1), LoadFailure.LimitReached(2))
            LoadFailure.LimitReached(1).toString() shouldBe "LimitReached(limit=1)"
            checkEquality(
                LoadFailure.SetupFailed(AddonId(GREETER)),
                LoadFailure.SetupFailed(AddonId(GREETER)),
                LoadFailure.SetupFailed(AddonId(BASE)),
            )
            LoadFailure.SetupFailed(AddonId(GREETER)).toString() shouldBe "SetupFailed(addon=$GREETER)"
            val started = LoadFailure.StartFailed(AddonId(GREETER), StartFailure.ShutdownRefused(AddonId(GREETER)))
            checkEquality(
                started,
                LoadFailure.StartFailed(AddonId(GREETER), StartFailure.ShutdownRefused(AddonId(GREETER))),
                LoadFailure.StartFailed(AddonId(BASE), StartFailure.ShutdownRefused(AddonId(GREETER))),
                LoadFailure.StartFailed(AddonId(GREETER), StartFailure.ShutdownRefused(AddonId(BASE))),
            )
            started.toString() shouldBe "StartFailed(addon=$GREETER, failure=ShutdownRefused(addon=$GREETER))"
            val unloaded = LoadFailure.UnloadFailed(UnloadFailure.NotLoaded(AddonId(GREETER)))
            checkEquality(
                unloaded,
                LoadFailure.UnloadFailed(UnloadFailure.NotLoaded(AddonId(GREETER))),
                LoadFailure.UnloadFailed(UnloadFailure.NotRunning),
            )
            unloaded.toString() shouldBe "UnloadFailed(failure=NotLoaded(addon=$GREETER))"
            LoadFailure.NotRunning.toString() shouldBe "NotRunning"
            LoadFailure.Reentrant.toString() shouldBe "Reentrant"
        }
    }
})

private fun codesOf(failure: LoadFailure?): List<Any> {
    val invalid = failure as? LoadFailure.Invalid ?: return listOf(failure ?: NONE)
    val errors = invalid.report.errors
    return errors.map { violation -> violation.code }
}

private suspend fun <T> withScopeResult(block: suspend (CoroutineScope) -> T): T {
    val result = CompletableDeferred<T>()
    withScope { scope -> result.complete(block(scope)) }
    return result.await()
}
