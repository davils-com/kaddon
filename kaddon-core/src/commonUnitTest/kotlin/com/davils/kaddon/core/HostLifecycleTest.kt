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
import com.davils.kaddon.core.fixture.HOST_NAME
import com.davils.kaddon.core.fixture.Watched
import com.davils.kaddon.core.fixture.testDispatcher
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.testHost
import com.davils.knot.failure.failures
import com.davils.knot.shutdown.shutdown
import com.davils.kollect.core.trace.Tracer
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private const val BASE: String = "test.base"
private const val TASK: String = "shared.task"
private const val WATCHED: String = "test.watched"
private const val STOPPED: String = "stopped"
private const val HOST_EVENTS: Int = 3
private const val ADDON_EVENTS: Int = 3

private val Base = createAddon<String>(id = BASE) { start { BASE } }

private val Optional = createAddon<String>(id = "test.optional") {
    val base = optional(Base)
    start { base.get() ?: "absent" }
}

private val Failing = createAddon<String>(id = "test.failing") {
    requires(Base)
    start { error("cannot start") }
}

private val Slow = createAddon<String>(id = "test.slow") { start { awaitCancellation() } }

private val SlowAfter = createAddon<String>(id = "test.slow-after") {
    start { "slow" }
    started { awaitCancellation() }
}

private fun sharing(id: String) = createAddon<String>(id = id) {
    shutdown { release { task(TASK) { action { } } } }
    start { id }
}

private fun watching(stopped: MutableStateFlow<List<String>>) = createAddon<Watched>(id = WATCHED) {
    shutdown { watched ->
        val name = watched.context.host.name
        release { task("$WATCHED.release") { action { stopped.update { names -> names + name } } } }
    }
    start {
        val job = scope.launch { awaitCancellation() }
        Watched(job, this)
    }
    stop { stopped.update { names -> names + STOPPED } }
}

private fun blocking(entered: CompletableDeferred<Unit>) = createAddon<String>(id = "test.blocking") {
    start {
        entered.complete(Unit)
        awaitCancellation()
    }
}

class HostLifecycleTest : FunSpec({
    context("a start") {
        test("starts every addon and hands every one its dependencies") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(Optional)
                    install(Base)
                }
                host.state.value shouldBe HostState.Created
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                host.state.value shouldBe HostState.Running
                host.addons.find(Base) shouldBe BASE
                host.handles.value.map { handle -> handle.state.value } shouldBe listOf(
                    AddonState.Running,
                    AddonState.Running,
                )
                host.toString() shouldBe "Host(${host.identity}, Running)"
                host.stop()
            }
        }

        test("hands an optional addon that is not installed as null") {
            withScope { scope ->
                val host = testHost(scope) { install(Optional) }
                host.start()
                host.addons.find(Optional) shouldBe "absent"
                host.addons.find(Base) shouldBe null
                host.stop()
            }
        }

        test("starts only once") {
            withScope { scope ->
                val host = testHost(scope) { install(Base) }
                host.start()
                host.start() shouldBe Outcome.Failure(StartFailure.AlreadyStarted)
                host.stop()
            }
        }

        test("hands every addon the context of the host") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val external = shutdown(scope)
                val stopped = MutableStateFlow(emptyList<String>())
                val watcher = watching(stopped)
                failures(scope).use { handler ->
                    val host = testHost(scope, dispatcher = testDispatcher()) {
                        telemetry {
                            events = bus
                            failures = handler
                        }
                        shutdown = external
                        install(watcher)
                    }
                    host.start()
                    val context = checkNotNull(host.addons.find(watcher)).context
                    context.host shouldBe host.identity
                    context.id shouldBe AddonId(WATCHED)
                    context.events shouldBeSameInstanceAs bus
                    context.meters shouldBeSameInstanceAs host.meters
                    context.shutdown shouldBeSameInstanceAs external
                    context.failures shouldBeSameInstanceAs handler
                    host.failures shouldBeSameInstanceAs handler
                    host.events shouldBeSameInstanceAs bus
                    context.tracer shouldBe Tracer.None
                    context.dispatcher shouldBe testDispatcher()
                    context.addons shouldBeSameInstanceAs host.addons
                    context.toString() shouldBe "AddonContext($WATCHED)"
                    host.stop()
                }
            }
        }

        test("stops at the next addon once the shutdown began") {
            withScope { scope ->
                val initiating = createAddon<String>(id = "test.initiating") {
                    start {
                        val _ = scope.launch(start = CoroutineStart.UNDISPATCHED) { shutdown.initiate() }
                        "initiating"
                    }
                }
                val host = testHost(scope) {
                    install(initiating)
                    install(Base)
                }
                host.start() shouldBe Outcome.Failure(StartFailure.ShuttingDown)
                host.stop()
                host.state.value shouldBe HostState.Failed
            }
        }

        test("is refused once the shutdown began") {
            withScope { scope ->
                val external = shutdown(scope)
                val host = testHost(scope) {
                    shutdown = external
                    install(Base)
                }
                external.initiate()
                host.start() shouldBe Outcome.Failure(StartFailure.ShuttingDown)
                host.state.value shouldBe HostState.Stopped
            }
        }

        test("withdraws every addon and fails the host when its coroutine is cancelled") {
            withScope { scope ->
                val entered = CompletableDeferred<Unit>()
                val host = testHost(scope) {
                    install(Base)
                    install(blocking(entered))
                }
                val starting = scope.launch(start = CoroutineStart.UNDISPATCHED) { host.start() }
                entered.await()
                starting.cancelAndJoin()
                host.state.value shouldBe HostState.Failed
                host.addons.find(Base) shouldBe null
                host.stop()
                host.state.value shouldBe HostState.Failed
            }
        }
    }

    context("a failed start") {
        test("stops every addon that started and reports the addon that failed") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, HostEvent.TOPIC)
                val stopped = MutableStateFlow(emptyList<String>())
                val watcher = watching(stopped)
                val host = testHost(scope) {
                    telemetry { events = bus }
                    install(watcher)
                    install(Base)
                    install(Failing)
                }
                val outcome = host.start()
                val failure = outcome.failureOrNull().shouldBeInstanceOf<StartFailure.AddonFailed>()
                failure.addon shouldBe AddonId("test.failing")
                failure.cause shouldBe IllegalStateException::class
                failure.toString() shouldBe "AddonFailed(addon=test.failing, cause=IllegalStateException)"
                host.state.value shouldBe HostState.Failed
                host.addons.find(Base) shouldBe null
                host.addons.find(watcher) shouldBe null
                host.handles.value.map { handle -> handle.state.value } shouldBe listOf(
                    AddonState.Stopped,
                    AddonState.Stopped,
                    AddonState.Failed,
                )
                recorder.awaitCount(1).single().payload shouldBe HostEvent.StartFailed(host.identity, failure)
                host.stop()
                stopped.value shouldBe listOf(STOPPED)
            }
        }

        test("reports an addon that does not start in time") {
            withScope { scope ->
                val host = testHost(scope) {
                    timeouts { start = 20.milliseconds }
                    install(Slow)
                }
                val expected = StartFailure.TimedOut(AddonId("test.slow"), StartPhase.Start, 20.milliseconds)
                host.start() shouldBe Outcome.Failure(expected)
                host.stop()
            }
        }

        test("reports an addon whose work after the start does not end in time") {
            withScope { scope ->
                val host = testHost(scope) {
                    timeouts { started = 20.milliseconds }
                    install(SlowAfter)
                }
                val expected = StartFailure.TimedOut(AddonId("test.slow-after"), StartPhase.Started, 20.milliseconds)
                host.start() shouldBe Outcome.Failure(expected)
                host.addons.find(SlowAfter) shouldBe null
                host.stop()
            }
        }

        test("refuses an addon whose shutdown task another addon already registered") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(sharing("test.one"))
                    install(sharing("test.two"))
                }
                host.start() shouldBe Outcome.Failure(StartFailure.ShutdownRefused(AddonId("test.two")))
                host.stop()
            }
        }
    }

    context("a stop") {
        test("stops the addons, runs their shutdown tasks, cancels their scopes and refuses another start") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, HostEvent.TOPIC)
                val addonRecorder = recorderOf(scope, bus, AddonEvent.TOPIC)
                val stopped = MutableStateFlow(emptyList<String>())
                val watcher = watching(stopped)
                val host = testHost(scope) {
                    telemetry { events = bus }
                    install(watcher)
                }
                host.start()
                val watched = checkNotNull(host.addons.find(watcher))
                host.stop()
                stopped.value shouldBe listOf(STOPPED, HOST_NAME)
                watched.job.isCancelled shouldBe true
                checkNotNull(watched.context.scope.coroutineContext[Job]).isCancelled shouldBe true
                host.state.value shouldBe HostState.Stopped
                host.start() shouldBe Outcome.Failure(StartFailure.ShuttingDown)
                recorder.awaitCount(HOST_EVENTS).map { envelope -> envelope.payload } shouldBe listOf(
                    HostEvent.Started(host.identity, listOf(AddonId(WATCHED))),
                    HostEvent.Stopping(host.identity),
                    HostEvent.Stopped(host.identity),
                )
                val id = AddonId(WATCHED)
                addonRecorder.awaitCount(ADDON_EVENTS).map { envelope -> envelope.payload } shouldBe listOf(
                    AddonEvent.Started(host.identity, id),
                    AddonEvent.Stopping(host.identity, id),
                    AddonEvent.Stopped(host.identity, id, isClean = true),
                )
            }
        }

        test("follows a shutdown the application initiates") {
            withScope { scope ->
                val external = shutdown(scope)
                val host = testHost(scope) {
                    shutdown = external
                    install(Base)
                }
                host.start()
                val done = CompletableDeferred<Unit>()
                scope.launch {
                    external.initiate()
                    done.complete(Unit)
                }
                done.await()
                host.state.value shouldBe HostState.Stopped
            }
        }

        test("stops a host that never started") {
            withScope { scope ->
                val host = testHost(scope) { install(Base) }
                host.stop()
                host.state.value shouldBe HostState.Stopped
                host.toString() shouldBe "Host(${host.identity}, Stopped)"
            }
        }
    }
})
