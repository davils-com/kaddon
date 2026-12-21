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

package com.davils.kaddon.testing

import com.davils.kaddon.core.HostOutcome
import com.davils.kaddon.core.HostState
import com.davils.kaddon.core.addon.AddonEvent
import com.davils.kaddon.core.addon.AddonId
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.validation.report.ValidationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

private const val LEDGER: String = "com.acme.ledger"
private const val BILLING: String = "com.acme.billing"
private const val INSTANCE: String = "com.acme.instance"
private const val REASON: String = "instance.handoff"
private const val STEPS: Int = 8

private suspend fun withScope(block: suspend (CoroutineScope) -> Unit) {
    val scope = CoroutineScope(SupervisorJob())
    try {
        block(scope)
    } finally {
        scope.cancel()
    }
}

class HostsTest : FunSpec({
    context("a test host") {
        test("has the identity of every test host") {
            withScope { scope ->
                val host = testHost(scope) {}
                host.identity.name shouldBe TestHosts.NAME
                host.identity.version shouldBe TestHosts.VERSION
                host.identity.instance shouldBe TestHosts.INSTANCE
                shouldThrow<ValidationException> { testHost(scope) { identity { name = "other" } } }
            }
        }

        test("runs recording addons in the order of their dependencies and records their events") {
            withScope { scope ->
                val recorder = LifecycleRecorder()
                val ledger = recordingAddon(LEDGER, recorder)
                val billing = recordingAddon(BILLING, recorder, ledger)
                val bus = testEventBus(scope)
                val events = recorderOf(scope, bus, AddonEvent.TOPIC)
                val logger = RecordingLogger()
                val tracer = RecordingTracer()
                val host = testHost(scope) {
                    this.logger = logger
                    telemetry {
                        this.events = bus
                        this.tracer = tracer
                    }
                    install(billing)
                    install(ledger)
                }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                host.addons.find(billing) shouldBe recorder
                val _ = host.stop()
                host.state.value shouldBe HostState.Stopped
                recorder.idsIn(LifecyclePhase.Setup) shouldBe listOf(AddonId(BILLING), AddonId(LEDGER))
                recorder.idsIn(LifecyclePhase.Start) shouldBe listOf(AddonId(LEDGER), AddonId(BILLING))
                recorder.idsIn(LifecyclePhase.Started).toSet() shouldBe setOf(AddonId(LEDGER), AddonId(BILLING))
                recorder.idsIn(LifecyclePhase.Stop) shouldBe listOf(AddonId(BILLING), AddonId(LEDGER))
                recorder.steps.size shouldBe STEPS
                recorder.toString() shouldBe "LifecycleRecorder(steps=8)"
                events.awaitCount(1).first().payload shouldNotBe null
                logger.records.isNotEmpty() shouldBe true
                tracer.spans.isNotEmpty() shouldBe true
            }
        }
    }

    context("a concluding addon") {
        test("concludes the start after its dependencies started and is stopped with them") {
            withScope { scope ->
                val recorder = LifecycleRecorder()
                val ledger = recordingAddon(LEDGER, recorder)
                val instance = concludingAddon(INSTANCE, recorder, REASON, ledger)
                val host = testHost(scope) {
                    install(instance)
                    install(ledger)
                }
                val started = host.start()
                val outcome = started.getOrNull().shouldBeInstanceOf<HostOutcome.Concluded>()
                outcome.addon shouldBe AddonId(INSTANCE)
                outcome.reason shouldBe REASON
                host.state.value shouldBe HostState.Stopped
                recorder.idsIn(LifecyclePhase.Start) shouldBe listOf(AddonId(LEDGER), AddonId(INSTANCE))
                recorder.idsIn(LifecyclePhase.Started) shouldBe emptyList()
                recorder.idsIn(LifecyclePhase.Stop) shouldBe listOf(AddonId(INSTANCE), AddonId(LEDGER))
                val _ = host.stop()
            }
        }
    }

    context("a lifecycle step") {
        test("is equal by its id and its phase and shows both") {
            val step = LifecycleStep(AddonId(LEDGER), LifecyclePhase.Start)
            step shouldBe LifecycleStep(AddonId(LEDGER), LifecyclePhase.Start)
            step.hashCode() shouldBe LifecycleStep(AddonId(LEDGER), LifecyclePhase.Start).hashCode()
            step shouldNotBe LifecycleStep(AddonId(BILLING), LifecyclePhase.Start)
            step shouldNotBe LifecycleStep(AddonId(LEDGER), LifecyclePhase.Stop)
            step.equals(LEDGER) shouldBe false
            step.toString() shouldBe "$LEDGER:Start"
        }
    }
})
