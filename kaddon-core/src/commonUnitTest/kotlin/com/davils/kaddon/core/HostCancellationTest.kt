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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.Base
import com.davils.kaddon.core.fixture.CallPhase
import com.davils.kaddon.core.fixture.Calls
import com.davils.kaddon.core.fixture.Greetings
import com.davils.kaddon.core.fixture.RecordingOrigin
import com.davils.kaddon.core.fixture.Trail
import com.davils.kaddon.core.fixture.testDispatcher
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.pipeline.PipelineResult
import com.davils.kaddon.testing.testHost
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

private const val GUARD: String = "test.guard"
private const val OLD: String = "old"
private const val NEW: String = "new"
private const val REQUEST: String = "request"

private fun slowCall(entered: CompletableDeferred<Unit>, gate: CompletableDeferred<Unit>) =
    createAddon<String>(id = GUARD) {
        intercept(Calls, CallPhase) { _ ->
            entered.complete(Unit)
            gate.await()
            context.mark(GUARD)
        }
        start { GUARD }
    }

private fun slowStop(entered: CompletableDeferred<Unit>, gate: CompletableDeferred<Unit>) =
    createAddon<String>(id = GUARD) {
        extend(Greetings, OLD)
        start { OLD }
        stop { _ ->
            entered.complete(Unit)
            gate.await()
        }
    }

private val Replacement = createAddon<String>(id = GUARD) {
    extend(Greetings, NEW)
    start { NEW }
}

private val BrokenReplacement = createAddon<String>(id = GUARD) {
    start { error("broken start") }
}

class HostCancellationTest : FunSpec({
    context("a cancellation while a change waits for running executions") {
        test("unloads nothing and lets the interceptors take part again") {
            withScope { scope ->
                val entered = CompletableDeferred<Unit>()
                val gate = CompletableDeferred<Unit>()
                val host = testHost(scope) {
                    install(Base)
                    install(slowCall(entered, gate))
                }
                host.start()
                val board = checkNotNull(host.addons.find(Base))
                val running = scope.async { board.calls.execute(REQUEST, Trail()) }
                entered.await()
                val change = scope.launch(testDispatcher()) { val _ = host.unload(AddonId(GUARD)) }
                val unguarded = Trail()
                board.calls.execute(REQUEST, unguarded) shouldBe PipelineResult.Completed(REQUEST)
                unguarded.marks.value shouldBe emptyList()
                change.cancelAndJoin()
                gate.complete(Unit)
                running.await() shouldBe PipelineResult.Completed(REQUEST)
                val trail = Trail()
                board.calls.execute(REQUEST, trail) shouldBe PipelineResult.Completed(REQUEST)
                trail.marks.value shouldBe listOf(GUARD)
                host.unload(AddonId(GUARD)).getOrNull()?.addons shouldBe listOf(AddonId(GUARD))
                host.stop()
            }
        }
    }

    context("a cancellation once an addon began to stop") {
        test("lets the unload run to its end") {
            withScope { scope ->
                val entered = CompletableDeferred<Unit>()
                val gate = CompletableDeferred<Unit>()
                val origin = RecordingOrigin()
                val host = testHost(scope) {
                    install(Base)
                    install(slowStop(entered, gate), origin)
                }
                host.start()
                val handle = host.handles.value.first { found -> found.id == AddonId(GUARD) }
                val change = scope.launch { val _ = host.unload(AddonId(GUARD)) }
                entered.await()
                change.cancel()
                gate.complete(Unit)
                change.join()
                handle.state.value shouldBe AddonState.Unloaded
                host.addons.find(Base)?.names shouldBe emptyList()
                origin.released.value shouldBe 1
                host.stop()
                origin.released.value shouldBe 1
            }
        }

        test("lets the reload run to its end with the new addon") {
            withScope { scope ->
                val entered = CompletableDeferred<Unit>()
                val gate = CompletableDeferred<Unit>()
                val origin = RecordingOrigin()
                val host = testHost(scope) {
                    install(Base)
                    install(slowStop(entered, gate), origin)
                }
                host.start()
                val change = scope.launch { val _ = host.reload(Replacement) }
                entered.await()
                change.cancel()
                gate.complete(Unit)
                change.join()
                host.addons.find(Base)?.names shouldBe listOf(NEW)
                host.addons.isRunning(Replacement) shouldBe true
                origin.released.value shouldBe 1
                host.stop()
            }
        }

        test("loads the old addon again when the new one does not start") {
            withScope { scope ->
                val entered = CompletableDeferred<Unit>()
                val gate = CompletableDeferred<Unit>()
                val origin = RecordingOrigin()
                val host = testHost(scope) {
                    install(Base)
                    install(slowStop(entered, gate), origin)
                }
                host.start()
                val change = scope.launch { val _ = host.reload(BrokenReplacement) }
                entered.await()
                change.cancel()
                gate.complete(Unit)
                change.join()
                host.addons.find(Base)?.names shouldBe listOf(OLD)
                val handle = host.handles.value.last()
                handle.state.value shouldBe AddonState.Running
                origin.released.value shouldBe 0
                host.stop()
                origin.released.value shouldBe 1
            }
        }
    }
})
