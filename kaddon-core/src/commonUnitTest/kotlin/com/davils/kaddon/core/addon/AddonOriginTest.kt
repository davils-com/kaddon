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
import com.davils.kaddon.core.HostState
import com.davils.kaddon.core.StartFailure
import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.fixture.BrokenOrigin
import com.davils.kaddon.core.fixture.Ping
import com.davils.kaddon.core.fixture.RecordingOrigin
import com.davils.kaddon.core.fixture.keyOf
import com.davils.kaddon.core.fixture.markOfCaller
import com.davils.kaddon.core.fixture.markOfScope
import com.davils.kaddon.core.fixture.named
import com.davils.kaddon.core.fixture.refusalsOf
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.testHost
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.kheck.record.LogValue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.milliseconds

private const val ARCHIVE: String = "archive"
private const val BEFORE_STOP: Int = 4
private const val TIMED_OUT: String = "timeout"
private const val MARKED: String = "test.marked"
private const val RELEASE_FAILED: String = "The origin of an addon could not be released"

private fun marked(seen: MutableStateFlow<List<String?>>) = createAddon<String>(id = MARKED) {
    subscribe(Ping.TOPIC) { _ -> seen.update { marks -> marks + markOfCaller() } }
    start {
        seen.update { marks -> marks + markOfCaller() + scope.markOfScope() }
        MARKED
    }
    started { seen.update { marks -> marks + markOfCaller() } }
    stop { seen.update { marks -> marks + markOfCaller() } }
}

private val Plain = createAddon<String>(id = "test.plain") { start { "plain" } }

private val Failing = createAddon<String>(id = "test.failing") { start { error("cannot start") } }

class AddonOriginTest : FunSpec({
    context("the code origin") {
        test("holds nothing to release and adds nothing to the context of the addon") {
            AddonOrigin.Code.description shouldBe "code"
            AddonOrigin.Code.release()
            AddonOrigin.Code.enter { 1 } shouldBe 1
            AddonOrigin.Code.toString() shouldBe "Code"
            withScope { scope ->
                val seen = MutableStateFlow(emptyList<String?>())
                val host = testHost(scope) { install(marked(seen)) }
                host.start()
                host.stop()
                seen.value shouldBe listOf(null, null, null, null)
            }
        }
    }

    context("an origin") {
        test("runs the setup through its entry and every callback and the scope of the addon within its context") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val origin = RecordingOrigin(ARCHIVE)
                val seen = MutableStateFlow(emptyList<String?>())
                val host = testHost(scope) {
                    telemetry { events = bus }
                    install(marked(seen), origin)
                }
                origin.entered.value shouldBe 1
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                bus[Ping.TOPIC].publish(Ping("first"))
                seen.first { marks -> marks.size == BEFORE_STOP }
                host.stop()
                seen.value shouldBe List(BEFORE_STOP + 1) { ARCHIVE }
            }
        }

        test("is released exactly once when the host stops") {
            withScope { scope ->
                val origin = RecordingOrigin()
                val host = testHost(scope) { install(Plain, origin) }
                host.start()
                origin.released.value shouldBe 0
                host.stop()
                host.stop()
                origin.released.value shouldBe 1
            }
        }

        test("is released exactly once when the start of the host failed") {
            withScope { scope ->
                val failing = RecordingOrigin("failing")
                val plain = RecordingOrigin("plain")
                val host = testHost(scope) {
                    install(Plain, plain)
                    install(Failing, failing)
                }
                val outcome = host.start()
                outcome.failureOrNull().shouldBeInstanceOf<StartFailure.AddonFailed>()
                failing.released.value shouldBe 1
                plain.released.value shouldBe 1
                host.stop()
                failing.released.value shouldBe 1
                plain.released.value shouldBe 1
            }
        }

        test("is released when the host stops without having started") {
            withScope { scope ->
                val origin = RecordingOrigin()
                val host = testHost(scope) { install(Plain, origin) }
                host.stop()
                origin.released.value shouldBe 1
            }
        }
    }

    context("an origin that fails") {
        test("fails the setup when its context or its entry fails") {
            listOf(BrokenOrigin.Part.Context, BrokenOrigin.Part.Enter).forEach { part ->
                val problems = refusalsOf {
                    named()
                    install(Plain, BrokenOrigin(part))
                }
                problems shouldBe listOf(keyOf("test.plain") to ViolationCodes.INVALID_SETUP)
            }
        }

        test("is reported when its release fails or does not end in time, and the host still stops") {
            val causes = mapOf(
                BrokenOrigin.Part.Release to "IllegalStateException",
                BrokenOrigin.Part.Hang to TIMED_OUT,
            )
            causes.forEach { (part, cause) ->
                withScope { scope ->
                    val logger = RecordingLogger()
                    val host = testHost(scope) {
                        this.logger = logger
                        timeouts { stop = 20.milliseconds }
                        install(Plain, BrokenOrigin(part))
                    }
                    host.start()
                    host.stop()
                    host.state.value shouldBe HostState.Stopped
                    val reported = logger.records.single { record -> record.message == RELEASE_FAILED }
                    reported.fields["cause"] shouldBe LogValue.Text(cause)
                }
            }
        }
    }
})
