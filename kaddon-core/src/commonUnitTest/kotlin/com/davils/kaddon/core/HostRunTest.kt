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
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.testHost
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val WORKER: String = "test.worker"
private const val CRASHING: String = "test.crashing"

private val Worker = createAddon<String>(id = WORKER) { start { WORKER } }

private fun crashing(launched: CompletableDeferred<Unit>) = createAddon<String>(id = CRASHING) {
    start { CRASHING }
    started {
        scope.launch {
            launched.complete(Unit)
            error("lost the connection")
        }
    }
}

class HostRunTest : FunSpec({
    context("a run") {
        test("starts the host and returns the report of its shutdown once it stopped") {
            withScope { scope ->
                val host = testHost(scope) { install(Worker) }
                val running = scope.async { host.run() }
                host.state.first { state -> state == HostState.Running }
                host.addons.find(Worker) shouldBe WORKER
                val _ = host.stop()
                running.await().getOrNull() shouldNotBe null
                host.state.value shouldBe HostState.Stopped
            }
        }

        test("stops the host and returns the failure when the start fails") {
            withScope { scope ->
                val failing = createAddon<String>(id = "test.failing") { start { error("cannot start") } }
                val host = testHost(scope) { install(failing) }
                val outcome = host.run()
                outcome.failureOrNull().shouldBeInstanceOf<StartFailure.AddonFailed>()
                host.shutdown.isStarted shouldBe true
                host.state.value shouldBe HostState.Failed
            }
        }
    }

    context("a failure of an addon while the host runs") {
        test("is published with the class of its cause, fails the addon and leaves the others running") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, AddonEvent.TOPIC)
                val launched = CompletableDeferred<Unit>()
                val crashing = crashing(launched)
                val host = testHost(scope) {
                    telemetry { events = bus }
                    install(Worker)
                    install(crashing)
                }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                launched.await()
                val events = recorder.awaitCount(3).map { envelope -> envelope.payload }
                val failed = events.filterIsInstance<AddonEvent.Failed>().single()
                failed.addon shouldBe AddonId(CRASHING)
                failed.cause shouldBe IllegalStateException::class
                failed.toString() shouldBe "Failed(host=${host.identity}, addon=$CRASHING, cause=IllegalStateException)"
                val handle = host.handles.value.last()
                handle.state.first { state -> state == AddonState.Failed }
                host.state.value shouldBe HostState.Running
                host.addons.find(Worker) shouldBe WORKER
                host.addons.running shouldBe listOf(AddonId(WORKER))
                host.addons.isRunning(Worker) shouldBe true
                host.addons.isRunning(crashing) shouldBe false
                host.addons.find(crashing) shouldBe CRASHING
                host.stop()
            }
        }
    }
})
