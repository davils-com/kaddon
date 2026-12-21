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
import com.davils.kaddon.core.addon.AddonEvent
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.HOST_NAME
import com.davils.kaddon.core.fixture.valuesOf
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.testHost
import com.davils.kollect.core.meterRegistry
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val FAULTY: String = "test.faulty"
private const val ADDONS: String = "kaddon.host.addons"
private const val CALLERS: Int = 8

private fun faulty(context: CompletableDeferred<AddonContext>) = createAddon<String>(id = FAULTY) {
    start { FAULTY }
    started { context.complete(this) }
}

private suspend fun Host.failed(context: AddonContext) {
    val _ = context.scope.launch { error("lost the connection") }
    val handle = handles.value.single()
    handle.state.first { state -> state == AddonState.Failed }
}

private fun Host.onlyState(): AddonState {
    val handle = handles.value.single()
    return handle.state.value
}

class HostRecoveryTest : FunSpec({
    context("the recovery of an addon that failed while it ran") {
        test("runs the addon again, publishes it, counts it and reports its health") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, AddonEvent.TOPIC)
                val registry = meterRegistry()
                val captured = CompletableDeferred<AddonContext>()
                val addon = faulty(captured)
                val host = testHost(scope) {
                    telemetry {
                        events = bus
                        meters = registry
                    }
                    install(addon)
                }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                val context = captured.await()
                host.failed(context)
                recorder.awaitCount(2).last().payload shouldBe AddonEvent.Failed(
                    host.identity,
                    AddonId(FAULTY),
                    IllegalStateException::class,
                )
                host.health().status shouldBe HealthStatus.Degraded
                registry.valuesOf(ADDONS)[listOf(HOST_NAME, "failed")] shouldBe 1.0
                host.addons.isRunning(addon) shouldBe false
                context.recovered() shouldBe true
                host.onlyState() shouldBe AddonState.Running
                host.addons.isRunning(addon) shouldBe true
                host.addons.running shouldBe listOf(AddonId(FAULTY))
                host.health().status shouldBe HealthStatus.Up
                registry.valuesOf(ADDONS)[listOf(HOST_NAME, "failed")] shouldBe 0.0
                registry.valuesOf(ADDONS)[listOf(HOST_NAME, "running")] shouldBe 1.0
                val events = recorder.awaitCount(3).map { envelope -> envelope.payload }
                events.last() shouldBe AddonEvent.Recovered(host.identity, AddonId(FAULTY))
                host.stop()
            }
        }

        test("can fail and recover again") {
            withScope { scope ->
                val captured = CompletableDeferred<AddonContext>()
                val host = testHost(scope) { install(faulty(captured)) }
                host.start()
                val context = captured.await()
                host.failed(context)
                context.recovered() shouldBe true
                host.failed(context)
                context.recovered() shouldBe true
                host.onlyState() shouldBe AddonState.Running
                host.stop()
            }
        }

        test("moves the addon only once when it is asked concurrently") {
            withScope { scope ->
                val captured = CompletableDeferred<AddonContext>()
                val host = testHost(scope) { install(faulty(captured)) }
                host.start()
                val context = captured.await()
                host.failed(context)
                val answers = List(CALLERS) { scope.async { context.recovered() } }.awaitAll()
                answers.count { answer -> answer } shouldBe 1
                host.stop()
            }
        }

        test("is logged as information with the id of the addon") {
            withScope { scope ->
                val logger = RecordingLogger()
                val captured = CompletableDeferred<AddonContext>()
                val host = testHost(scope) {
                    this.logger = logger
                    install(faulty(captured))
                }
                host.start()
                val context = captured.await()
                host.failed(context)
                context.recovered() shouldBe true
                val recovered = logger.records.single { record -> record.message == "An addon recovered" }
                recovered.level shouldBe LogLevel.Info
                host.stop()
            }
        }
    }

    context("a recovery that does not apply") {
        test("leaves a running addon as it is and publishes nothing") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, AddonEvent.TOPIC)
                val captured = CompletableDeferred<AddonContext>()
                val host = testHost(scope) {
                    telemetry { events = bus }
                    install(faulty(captured))
                }
                host.start()
                captured.await().recovered() shouldBe false
                host.stop()
                val events = recorder.awaitCount(3).map { envelope -> envelope.payload }
                events.none { event -> event is AddonEvent.Recovered } shouldBe true
            }
        }

        test("leaves a stopped addon stopped") {
            withScope { scope ->
                val captured = CompletableDeferred<AddonContext>()
                val host = testHost(scope) { install(faulty(captured)) }
                host.start()
                val context = captured.await()
                host.failed(context)
                host.stop()
                context.recovered() shouldBe false
                host.onlyState() shouldBe AddonState.Stopped
            }
        }

        test("leaves an addon whose start failed failed") {
            withScope { scope ->
                val captured = CompletableDeferred<AddonContext>()
                val broken = createAddon<String>(id = FAULTY) {
                    start {
                        captured.complete(this)
                        error("cannot start")
                    }
                }
                val host = testHost(scope) { install(broken) }
                host.start()
                captured.await().recovered() shouldBe false
                host.onlyState() shouldBe AddonState.Failed
                host.stop()
            }
        }
    }
})
