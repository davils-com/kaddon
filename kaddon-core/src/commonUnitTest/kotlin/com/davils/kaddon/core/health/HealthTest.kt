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

package com.davils.kaddon.core.health

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.RecordingOrigin
import com.davils.kaddon.core.fixture.checkEquality
import com.davils.kaddon.core.fixture.markOfCaller
import com.davils.kaddon.core.fixture.testHost
import com.davils.kaddon.core.fixture.withScope
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private const val STEADY: String = "test.steady"
private const val TIRED: String = "test.tired"
private const val BROKEN: String = "test.broken"
private const val SLOW: String = "test.slow"
private const val MARKED: String = "test.marked"
private const val CRASHING: String = "test.crashing"
private const val ARCHIVE: String = "archive"

private val Steady = createAddon<String>(id = STEADY) {
    start { STEADY }
}

private val Tired = createAddon<String>(id = TIRED) {
    health { _ -> HealthStatus.Up }
    health { _ -> HealthStatus.Degraded }
    start { TIRED }
}

private val Broken = createAddon<String>(id = BROKEN) {
    health { _ -> error("no answer") }
    start { BROKEN }
}

private val Slow = createAddon<String>(id = SLOW) {
    health { _ -> awaitCancellation() }
    start { SLOW }
}

private val Anchored = createAddon<String>(id = MARKED) {
    health { instance ->
        val isMarked = markOfCaller() == ARCHIVE && instance == MARKED
        HealthStatus.Up.takeIf { isMarked } ?: HealthStatus.Down
    }
    start { MARKED }
}

private fun crashing(launched: CompletableDeferred<Unit>) = createAddon<String>(id = CRASHING) {
    start { CRASHING }
    started {
        scope.launch {
            launched.complete(Unit)
            error("lost the connection")
        }
    }
}

private fun healthOf(id: String, status: HealthStatus, state: AddonState = AddonState.Running) =
    AddonHealth(addon = AddonId(id), status = status, state = state)

class HealthTest : FunSpec({
    context("the health of a running host") {
        test("is the worst health its addons report, within the origin of each addon") {
            withScope { scope ->
                val origin = RecordingOrigin()
                val host = testHost(scope) {
                    timeouts { health = 50.milliseconds }
                    install(Steady)
                    install(Anchored, origin)
                    install(Tired)
                }
                host.start()
                host.health() shouldBe HealthReport(
                    status = HealthStatus.Degraded,
                    addons = listOf(
                        healthOf(STEADY, HealthStatus.Up),
                        healthOf(MARKED, HealthStatus.Up),
                        healthOf(TIRED, HealthStatus.Degraded),
                    ),
                )
                host.stop()
            }
        }

        test("is down for an addon whose check fails or does not end in time") {
            withScope { scope ->
                val host = testHost(scope) {
                    timeouts { health = 50.milliseconds }
                    install(Broken)
                    install(Slow)
                }
                host.start()
                val report = host.health()
                report.status shouldBe HealthStatus.Down
                report.addons shouldBe listOf(
                    healthOf(BROKEN, HealthStatus.Down),
                    healthOf(SLOW, HealthStatus.Down),
                )
                host.stop()
            }
        }

        test("counts an addon that failed while it ran as degraded") {
            withScope { scope ->
                val launched = CompletableDeferred<Unit>()
                val host = testHost(scope) {
                    install(Steady)
                    install(crashing(launched))
                }
                host.start()
                launched.await()
                val handle = host.handles.value.last()
                val _ = handle.state.first { state -> state == AddonState.Failed }
                host.health() shouldBe HealthReport(
                    status = HealthStatus.Degraded,
                    addons = listOf(
                        healthOf(STEADY, HealthStatus.Up),
                        healthOf(CRASHING, HealthStatus.Down, AddonState.Failed),
                    ),
                )
                host.stop()
            }
        }
    }

    context("the health of a host that does not run") {
        test("is down with every addon down") {
            withScope { scope ->
                val host = testHost(scope) { install(Steady) }
                host.health() shouldBe HealthReport(
                    status = HealthStatus.Down,
                    addons = listOf(healthOf(STEADY, HealthStatus.Down, AddonState.Installed)),
                )
                val empty = testHost(scope) { }
                empty.health() shouldBe HealthReport(status = HealthStatus.Down, addons = emptyList())
            }
        }
    }

    context("the health of a host without addons") {
        test("is up while it runs") {
            withScope { scope ->
                val host = testHost(scope) { }
                host.start()
                host.health() shouldBe HealthReport(status = HealthStatus.Up, addons = emptyList())
                host.stop()
            }
        }
    }

    context("the values of health") {
        test("are equal by their content and show no value") {
            val up = healthOf(STEADY, HealthStatus.Up)
            checkEquality(
                up,
                healthOf(STEADY, HealthStatus.Up),
                healthOf(TIRED, HealthStatus.Up),
                healthOf(STEADY, HealthStatus.Down),
                healthOf(STEADY, HealthStatus.Up, AddonState.Stopped),
            )
            up.toString() shouldBe "AddonHealth($STEADY, Up, Running)"
            val report = HealthReport(status = HealthStatus.Up, addons = listOf(up))
            checkEquality(
                report,
                HealthReport(status = HealthStatus.Up, addons = listOf(up)),
                HealthReport(status = HealthStatus.Degraded, addons = listOf(up)),
                HealthReport(status = HealthStatus.Up, addons = emptyList()),
            )
            report.toString() shouldBe "HealthReport(Up, addons=[$up])"
        }
    }
})
