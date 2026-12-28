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

import com.davils.kaddon.core.addon.AddonContext
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.BLOCKED
import com.davils.kaddon.core.fixture.Blockade
import com.davils.kaddon.core.fixture.Board
import com.davils.kaddon.core.fixture.CallPhase
import com.davils.kaddon.core.fixture.Calls
import com.davils.kaddon.core.fixture.Drains
import com.davils.kaddon.core.fixture.Filters
import com.davils.kaddon.core.fixture.ForeignSetup
import com.davils.kaddon.core.fixture.GATEWAY
import com.davils.kaddon.core.fixture.Guards
import com.davils.kaddon.core.fixture.Marked
import com.davils.kaddon.core.fixture.REQUEST
import com.davils.kaddon.core.fixture.ROUTED
import com.davils.kaddon.core.fixture.RecordingOrigin
import com.davils.kaddon.core.fixture.Routes
import com.davils.kaddon.core.fixture.SERVER
import com.davils.kaddon.core.fixture.Trail
import com.davils.kaddon.core.fixture.gateway
import com.davils.kaddon.core.fixture.isLive
import com.davils.kaddon.core.fixture.routed
import com.davils.kaddon.core.fixture.server
import com.davils.kaddon.core.fixture.testDispatcher
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.pipeline.PipelineResult
import com.davils.kaddon.testing.LoggedRecord
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.testHost
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds

private const val OTHER: String = "test.other"
private const val WAITING: String = "test.waiting"
private const val SECRET: String = "secret"
private const val NOT_DRAINED: String = "An addon did not drain the extensions that leave its point"
private const val NOT_RESUMED: String = "An addon did not resume the extensions that stay on its point"
private const val DRAINED: String = "drain:[$ROUTED]"
private const val RESUMED: String = "resume:[$ROUTED]"
private const val STOPPED: String = "stop:$ROUTED"
private const val SERVER_STOPPED: String = "stop:$SERVER"

private val GUARDS_DRAINED: String = "drain:${Guards.name}:[$ROUTED]"
private val GUARDS_RESUMED: String = "resume:${Guards.name}:[$ROUTED]"

private val brokenSteps: List<suspend AddonContext.(Board) -> Unit> = listOf(
    { _ -> error(SECRET) },
    { _ -> throw CancellationException(SECRET) },
    { _ -> awaitCancellation() },
)

private val brokenCauses: List<String> = listOf("IllegalStateException", "IllegalStateException", "timeout")

private fun lateFailing(trail: Trail) = routed(trail) { started { error("broken after the start") } }

private val Unstarted = createAddon<String>(id = ROUTED) {
    extend(Routes, ROUTED)
    start { error("broken start") }
}

private val Foreign = createAddon<String>(id = "test.foreign") {
    val _ = ForeignSetup(this).declare(point = Routes, drain = { _, _ -> }, resume = { _, _ -> })
    start { "foreign" }
}

private fun RecordingLogger.causeOf(message: String): String {
    val found = records.single { record -> record.message == message }
    val cause = checkNotNull(found.fields["cause"])
    return cause.toString()
}

class HostDrainTest : FunSpec({
    context("the drain of a point") {
        test("runs while the leaving addon still runs with all it brought and before it stops") {
            withScope { scope ->
                val trail = Trail()
                val drains = Drains(onDrain = { board ->
                    val _ = board.calls.execute(REQUEST, trail)
                    trail.mark("running:${addons.isLive(ROUTED)}:${board.names}")
                })
                val server = server(trail, drains)
                val host = testHost(scope) {
                    install(server)
                    install(routed(trail) { intercept(Calls, CallPhase) { _ -> context.mark(BLOCKED) } })
                    install(routed(trail, OTHER))
                }
                host.start()
                val report = host.unload(AddonId(ROUTED)).getOrNull()
                report?.isClean shouldBe true
                trail.marks.value shouldBe listOf(DRAINED, BLOCKED, "running:true:[$ROUTED, $OTHER]", STOPPED)
                host.addons.find(server)?.names shouldBe listOf(OTHER)
                host.stop()
            }
        }

        test("holds the unload until it ends") {
            withScope { scope ->
                val trail = Trail()
                val gate = CompletableDeferred<Unit>()
                val host = testHost(scope) {
                    install(server(trail, Drains(onDrain = { _ -> gate.await() })))
                    install(routed(trail))
                }
                host.start()
                val unloading = scope.async { host.unload(AddonId(ROUTED)) }
                trail.marks.first { marks -> marks.isNotEmpty() }
                unloading.isActive shouldBe true
                host.addons.isLive(ROUTED) shouldBe true
                gate.complete(Unit)
                unloading.await().getOrNull()?.isClean shouldBe true
                trail.marks.value shouldBe listOf(DRAINED, STOPPED)
                host.stop()
            }
        }

        test("runs within the origin of the addon that declares it and refuses a change of the host") {
            withScope { scope ->
                val trail = Trail()
                val hosted = CompletableDeferred<Host>()
                val seen = CompletableDeferred<Pair<String?, UnloadFailure?>>()
                val drains = Drains(onDrain = { _ ->
                    val origin = currentCoroutineContext()[Marked]?.name
                    val refused = hosted.await().unload(AddonId(ROUTED))
                    seen.complete(origin to refused.failureOrNull())
                })
                val host = testHost(scope) {
                    install(server(trail, drains), RecordingOrigin(SERVER))
                    install(routed(trail), RecordingOrigin(ROUTED))
                }
                hosted.complete(host)
                host.start()
                host.unload(AddonId(ROUTED)).getOrNull()?.isClean shouldBe true
                seen.await() shouldBe (SERVER to UnloadFailure.Reentrant)
                host.stop()
            }
        }

        test("does not run for a point the leaving addon does not extend") {
            withScope { scope ->
                val trail = Trail()
                val host = testHost(scope) {
                    install(server(trail))
                    install(gateway(trail))
                    install(routed(trail))
                }
                host.start()
                host.unload(AddonId(GATEWAY)).getOrNull()?.isClean shouldBe true
                trail.marks.value shouldBe emptyList()
                host.unload(AddonId(ROUTED)).getOrNull()?.isClean shouldBe true
                trail.marks.value shouldBe listOf(DRAINED, STOPPED)
                host.stop()
            }
        }

        test("runs for the addon that started last first and for its points in the order it declared them") {
            withScope { scope ->
                val trail = Trail()
                val host = testHost(scope) {
                    install(server(trail))
                    install(gateway(trail))
                    install(
                        routed(trail) {
                            extend(Filters, ROUTED)
                            extend(Guards, ROUTED)
                        },
                    )
                }
                host.start()
                host.unload(AddonId(ROUTED)).getOrNull()?.isClean shouldBe true
                trail.marks.value shouldBe listOf(
                    GUARDS_DRAINED,
                    "drain:${Filters.name}:[$ROUTED]",
                    DRAINED,
                    STOPPED,
                )
                host.stop()
            }
        }

        test("still runs when the addon that declares it failed while it ran") {
            withScope { scope ->
                val trail = Trail()
                val contexts = CompletableDeferred<AddonContext>()
                val failing = createAddon<String>(id = GATEWAY) {
                    val _ = declare(
                        point = Routes,
                        drain = { instance, _ -> trail.mark("drain:$instance") },
                        resume = { _, _ -> },
                    )
                    start { GATEWAY.also { _ -> contexts.complete(this) } }
                }
                val host = testHost(scope) {
                    install(failing)
                    install(routed(trail))
                }
                host.start()
                contexts.await().scope.launch { error("broken") }
                val handle = host.handles.value.first()
                handle.state.first { state -> state == AddonState.Failed }
                host.unload(AddonId(ROUTED)).getOrNull()?.isClean shouldBe true
                trail.marks.value shouldBe listOf("drain:$GATEWAY", STOPPED)
                host.stop()
            }
        }
    }

    context("the drain of a cascade") {
        test("hands over the extensions of all leaving addons at once before the first one stops") {
            withScope { scope ->
                val trail = Trail()
                val first = routed(trail)
                val host = testHost(scope) {
                    install(server(trail))
                    install(first)
                    install(routed(trail, OTHER, first))
                }
                host.start()
                host.unload(AddonId(ROUTED), UnloadPolicy.Cascade).getOrNull()?.isClean shouldBe true
                trail.marks.value shouldBe listOf("drain:[$ROUTED, $OTHER]", "stop:$OTHER", STOPPED)
                host.stop()
            }
        }

        test("hands over every extension of a point whose addon leaves itself") {
            withScope { scope ->
                val trail = Trail()
                val server = server(trail)
                val host = testHost(scope) {
                    install(server)
                    install(routed(trail, ROUTED, server))
                    install(routed(trail, WAITING))
                }
                host.start()
                host.unload(AddonId(SERVER)).failureOrNull() shouldBe
                    UnloadFailure.HasDependents(addon = AddonId(SERVER), dependents = listOf(AddonId(ROUTED)))
                trail.marks.value shouldBe emptyList()
                host.unload(AddonId(SERVER), UnloadPolicy.Cascade).getOrNull()?.isClean shouldBe true
                trail.marks.value shouldBe listOf("drain:[$WAITING, $ROUTED]", STOPPED, SERVER_STOPPED)
                host.addons.installed shouldBe listOf(AddonId(WAITING))
                host.stop()
            }
        }
    }

    context("a drain that fails or does not end in time") {
        test("is logged and reported and the addon is unloaded anyway") {
            withScope { scope ->
                brokenSteps.zip(brokenCauses).forEach { (step, cause) ->
                    val trail = Trail()
                    val logger = RecordingLogger()
                    val host = testHost(scope) {
                        this.logger = logger
                        timeouts { drain = 50.milliseconds }
                        install(gateway(trail))
                        install(server(trail, Drains(onDrain = step)))
                        install(routed(trail) { extend(Guards, ROUTED) })
                    }
                    host.start()
                    val report = host.unload(AddonId(ROUTED)).getOrNull()
                    report?.addons shouldBe listOf(AddonId(ROUTED))
                    report?.unclean shouldBe emptyList()
                    report?.undrained shouldBe listOf(AddonId(SERVER))
                    report?.isClean shouldBe false
                    trail.marks.value shouldBe listOf(DRAINED, GUARDS_DRAINED, STOPPED)
                    logger.causeOf(NOT_DRAINED) shouldContain cause
                    logger.records.joinToString(transform = LoggedRecord::toString) shouldNotContain SECRET
                    host.addons.isLive(SERVER) shouldBe true
                    host.stop()
                }
            }
        }
    }

    context("an unload that is refused because an execution does not end") {
        test("resumes the drained points in the reverse order once the interceptors take part again") {
            withScope { scope ->
                val trail = Trail()
                val blockade = Blockade()
                val drains = Drains(onResume = { board ->
                    blockade.lift()
                    val _ = board.calls.execute(REQUEST, trail)
                })
                val server = server(trail, drains)
                val host = testHost(scope) {
                    timeouts { drain = 50.milliseconds }
                    install(server)
                    install(gateway(trail))
                    install(blockade.addon(trail) { extend(Guards, ROUTED) })
                }
                host.start()
                val board = checkNotNull(host.addons.find(server))
                val running = blockade.occupy(scope, board)
                host.unload(AddonId(ROUTED)).failureOrNull() shouldBe UnloadFailure.Busy(AddonId(ROUTED))
                trail.marks.value shouldBe listOf(
                    GUARDS_DRAINED,
                    DRAINED,
                    RESUMED,
                    BLOCKED,
                    GUARDS_RESUMED,
                )
                running.await() shouldBe PipelineResult.Completed(REQUEST)
                board.names shouldBe listOf(ROUTED)
                host.unload(AddonId(ROUTED)).getOrNull()?.isClean shouldBe true
                host.stop()
            }
        }

        test("resumes a point whose drain failed and stays refused when the resume fails too") {
            withScope { scope ->
                brokenSteps.zip(brokenCauses).forEach { (step, cause) ->
                    val trail = Trail()
                    val logger = RecordingLogger()
                    val blockade = Blockade()
                    val server = server(trail, Drains(onDrain = step, onResume = step))
                    val host = testHost(scope) {
                        this.logger = logger
                        timeouts { drain = 50.milliseconds }
                        install(gateway(trail))
                        install(server)
                        install(blockade.addon(trail) { extend(Guards, ROUTED) })
                    }
                    host.start()
                    val running = blockade.occupy(scope, checkNotNull(host.addons.find(server)))
                    host.unload(AddonId(ROUTED)).failureOrNull() shouldBe UnloadFailure.Busy(AddonId(ROUTED))
                    trail.marks.value.takeLast(2) shouldBe listOf(GUARDS_RESUMED, RESUMED)
                    logger.causeOf(NOT_RESUMED) shouldContain cause
                    host.addons.isLive(ROUTED) shouldBe true
                    blockade.lift()
                    running.await() shouldBe PipelineResult.Completed(REQUEST)
                    host.stop()
                }
            }
        }

        test("resumes for a refused reload as well") {
            withScope { scope ->
                val trail = Trail()
                val blockade = Blockade()
                val server = server(trail)
                val host = testHost(scope) {
                    timeouts { drain = 50.milliseconds }
                    install(server)
                    install(blockade.addon(trail))
                }
                host.start()
                val running = blockade.occupy(scope, checkNotNull(host.addons.find(server)))
                host.reload(routed(trail)).failureOrNull() shouldBe
                    LoadFailure.UnloadFailed(UnloadFailure.Busy(AddonId(ROUTED)))
                trail.marks.value shouldBe listOf(DRAINED, RESUMED)
                blockade.lift()
                running.await() shouldBe PipelineResult.Completed(REQUEST)
                host.stop()
            }
        }
    }

    context("a cancellation of the caller") {
        test("ends a running drain, resumes only the points that were asked and unloads nothing") {
            withScope { scope ->
                val trail = Trail()
                val host = testHost(scope) {
                    install(gateway(trail))
                    install(server(trail, Drains(onDrain = { _ -> awaitCancellation() })))
                    install(routed(trail) { extend(Guards, ROUTED) })
                }
                host.start()
                val change = scope.launch { val _ = host.unload(AddonId(ROUTED)) }
                trail.marks.first { marks -> marks.isNotEmpty() }
                change.cancelAndJoin()
                trail.marks.value shouldBe listOf(DRAINED, RESUMED)
                host.addons.isLive(ROUTED) shouldBe true
                host.stop()
            }
        }

        test("resumes the drained points while the unload waits for running executions") {
            withScope { scope ->
                val trail = Trail()
                val blockade = Blockade()
                val server = server(trail)
                val host = testHost(scope, testDispatcher()) {
                    install(server)
                    install(blockade.addon(trail))
                }
                host.start()
                val running = blockade.occupy(scope, checkNotNull(host.addons.find(server)))
                val change = scope.launch(testDispatcher()) { val _ = host.unload(AddonId(ROUTED)) }
                trail.marks.value shouldBe listOf(DRAINED)
                change.cancelAndJoin()
                trail.marks.value shouldBe listOf(DRAINED, RESUMED)
                blockade.lift()
                running.await() shouldBe PipelineResult.Completed(REQUEST)
                host.unload(AddonId(ROUTED)).getOrNull()?.isClean shouldBe true
                host.stop()
            }
        }
    }

    context("the drain of a reload") {
        test("runs for the old addon, which the new one or the old one follows on the point without a resume") {
            withScope { scope ->
                val trail = Trail()
                val server = server(trail)
                val host = testHost(scope) {
                    install(server)
                    install(routed(trail))
                }
                host.start()
                host.reload(routed(trail)).getOrNull()?.id shouldBe AddonId(ROUTED)
                trail.marks.value shouldBe listOf(DRAINED, STOPPED)
                val failure = host.reload(Unstarted).failureOrNull()
                (failure is LoadFailure.StartFailed) shouldBe true
                trail.marks.value shouldBe listOf(DRAINED, STOPPED, DRAINED, STOPPED)
                host.addons.find(server)?.names shouldBe listOf(ROUTED)
                host.addons.isLive(ROUTED) shouldBe true
                host.stop()
            }
        }
    }

    context("the drain of a failed load") {
        test("runs when the work after the start fails, because the addon ran") {
            withScope { scope ->
                val trail = Trail()
                val server = server(trail)
                val host = testHost(scope) { install(server) }
                host.start()
                (host.load(lateFailing(trail)).failureOrNull() is LoadFailure.StartFailed) shouldBe true
                trail.marks.value shouldBe listOf(DRAINED, STOPPED)
                host.addons.find(server)?.names shouldBe emptyList()
                host.stop()
            }
        }

        test("does not run when the start fails, because the addon never ran") {
            withScope { scope ->
                val trail = Trail()
                val server = server(trail)
                val host = testHost(scope) { install(server) }
                host.start()
                (host.load(Unstarted).failureOrNull() is LoadFailure.StartFailed) shouldBe true
                trail.marks.value shouldBe emptyList()
                host.addons.find(server)?.names shouldBe emptyList()
                host.stop()
            }
        }
    }

    context("a host that stops or does not start") {
        test("runs no drain, because nothing leaves a point") {
            withScope { scope ->
                val stopped = Trail()
                val host = testHost(scope) {
                    install(server(stopped))
                    install(routed(stopped))
                }
                host.start()
                host.stop()
                stopped.marks.value shouldBe listOf(STOPPED, SERVER_STOPPED)
                val failed = Trail()
                val broken = testHost(scope) {
                    install(server(failed))
                    install(lateFailing(failed))
                }
                (broken.start().failureOrNull() is StartFailure.AddonFailed) shouldBe true
                failed.marks.value shouldBe listOf(STOPPED, SERVER_STOPPED)
            }
        }
    }

    context("a setup of another implementation") {
        test("refuses a point with a drain instead of ignoring the drain") {
            withScope { scope ->
                val host = testHost(scope) { }
                host.start()
                host.load(Foreign).failureOrNull() shouldBe LoadFailure.SetupFailed(AddonId("test.foreign"))
                host.stop()
            }
        }
    }
})
