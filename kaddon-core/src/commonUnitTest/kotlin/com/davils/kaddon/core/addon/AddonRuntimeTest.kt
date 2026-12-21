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

import com.davils.kaddon.core.HostOutcome
import com.davils.kaddon.core.StartFailure
import com.davils.kaddon.core.fixture.Ping
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.testing.MapSettings
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.testHost
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.kheck.record.LogValue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val LISTENER: String = "test.listener"
private const val SECRET: String = "token"

private fun listening(received: MutableStateFlow<List<String>>) = createAddon<String>(id = LISTENER) {
    subscribe(Ping.TOPIC) { envelope -> received.update { texts -> texts + envelope.payload.text } }
    start { LISTENER }
}

private const val CONFIGURED: String = "test.configured"

private val Configured = createAddon<String>(id = CONFIGURED) { start { settings.value(SECRET).orEmpty() } }

private val FailingStop = createAddon<String>(id = "test.failing-stop") {
    start { "failing" }
    stop { error("cannot stop") }
}

private val SlowStop = createAddon<String>(id = "test.slow-stop") {
    start { "slow" }
    stop { awaitCancellation() }
}

private val Stubborn = createAddon<String>(id = "test.stubborn") {
    start {
        val _ = scope.launch { withContext(NonCancellable) { delay(10.seconds) } }
        "stubborn"
    }
}

class AddonRuntimeTest : FunSpec({
    context("a subscription") {
        test("hands the events of its topic to the addon while it runs") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val received = MutableStateFlow(emptyList<String>())
                val host = testHost(scope) {
                    telemetry { events = bus }
                    install(listening(received))
                }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                val topic = bus[Ping.TOPIC]
                topic.publish(Ping("first"))
                received.first { texts -> texts == listOf("first") }
                host.stop()
                topic.hasConsumers shouldBe false
            }
        }

        test("attaches to a topic that is declared already") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val _ = recorderOf(scope, bus, Ping.TOPIC)
                val received = MutableStateFlow(emptyList<String>())
                val host = testHost(scope) {
                    telemetry { events = bus }
                    install(listening(received))
                }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                bus[Ping.TOPIC].publish(Ping("second"))
                received.first { texts -> texts == listOf("second") }
                host.stop()
            }
        }
    }

    context("a subscription to a bus that is closed") {
        test("fails the start of the addon") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val host = testHost(scope) {
                    telemetry { events = bus }
                    install(listening(MutableStateFlow(emptyList())))
                }
                val _ = bus.close()
                val outcome = host.start()
                val failure = outcome.failureOrNull().shouldBeInstanceOf<StartFailure.AddonFailed>()
                failure.addon shouldBe AddonId(LISTENER)
                host.stop()
            }
        }
    }

    context("the settings") {
        test("come from the provider of the host") {
            withScope { scope ->
                val host = testHost(scope) {
                    settings { id -> MapSettings(mapOf(SECRET to id.value)) }
                    install(Configured)
                }
                host.start()
                host.addons.find(Configured) shouldBe CONFIGURED
                host.stop()
            }
        }

        test("fail the start of the addon when the provider fails") {
            withScope { scope ->
                val host = testHost(scope) {
                    settings { _ -> error("no settings") }
                    install(Configured)
                }
                val expected = StartFailure.AddonFailed(AddonId(CONFIGURED), IllegalStateException::class)
                host.start() shouldBe Outcome.Failure(expected)
                host.stop()
            }
        }
    }

    context("a stop") {
        test("that fails or runs out of time still withdraws the addon") {
            withScope { scope ->
                val host = testHost(scope) {
                    timeouts { stop = 20.milliseconds }
                    install(FailingStop)
                    install(SlowStop)
                }
                host.start()
                host.stop()
                host.handles.value.map { handle -> handle.state.value } shouldBe listOf(
                    AddonState.Stopped,
                    AddonState.Stopped,
                )
                host.addons.find(FailingStop) shouldBe null
            }
        }

        test("reports the coroutines of an addon that do not end in time") {
            withScope { scope ->
                val logger = RecordingLogger()
                val host = testHost(scope) {
                    this.logger = logger
                    timeouts { stop = 20.milliseconds }
                    install(Stubborn)
                }
                host.start()
                host.stop()
                val stopped = logger.records.single { record -> record.message == "An addon stopped" }
                stopped.fields["retained"] shouldBe LogValue.Integer(1L)
                stopped.fields["clean"] shouldBe LogValue.Bool(true)
            }
        }
    }
})
