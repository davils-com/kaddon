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

package com.davils.kaddon.core.pipeline

import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.RecordingLogger
import com.davils.kaddon.core.fixture.Trail
import com.davils.kaddon.core.fixture.keyOf
import com.davils.kaddon.core.fixture.named
import com.davils.kaddon.core.fixture.recorderOf
import com.davils.kaddon.core.fixture.refusalsOf
import com.davils.kaddon.core.fixture.testHost
import com.davils.kaddon.core.fixture.withScope
import com.davils.konfetti.testing.testEventBus
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow

private const val OWNER: String = "test.owner"
private const val FIRST: String = "test.first"
private const val SECOND: String = "test.second"
private const val CALLS: String = "test.calls"
private const val SUBJECT: String = "request"
private const val FAILING: String = "test.failing"
private const val SECRET: String = "secret"
private const val INTERCEPTORS: Int = 3

private val Setup = PipelinePhase("setup")
private val Call = PipelinePhase("call")

private val Calls = pipelineDefinition<String, Trail>(CALLS) {
    phase(Setup)
    phase(Call)
}

private val Isolated = pipelineDefinition<String, Trail>("test.isolated") {
    phase(Call)
    failurePolicy = FailurePolicy.Isolate
}

private val Other = pipelineDefinition<Int, Trail>(CALLS) {
    phase(Setup)
    phase(Call)
}

private val Owner = createAddon<Pipeline<String, Trail>>(id = OWNER) {
    val calls = declare(Calls)
    intercept(Calls, Call) { subject -> context.mark("owner:$subject") }
    start { calls }
}

private val IsolatedOwner = createAddon<Pipeline<String, Trail>>(id = "test.isolated-owner") {
    val isolated = declare(Isolated)
    start { isolated }
}

private fun intercepting(id: String) = createAddon<String>(id = id) {
    intercept(Calls, Call) { subject -> context.mark("$id:call:$subject") }
    intercept(Calls, Setup) { subject ->
        context.mark("$id:setup:$subject")
        proceed()
    }
    intercept(Calls, Call) { _ -> context.mark("$id:call-again") }
    start { id }
}

private val Wrapping = createAddon<String>(id = "test.wrapping") {
    intercept(Calls, Setup) { _ ->
        context.mark("before")
        proceedWith("changed")
        context.mark("after")
    }
    start { "wrapping" }
}

private val Finishing = createAddon<String>(id = "test.finishing") {
    intercept(Calls, Setup) { _ ->
        context.mark("finishing:$phase:$addon")
        finish()
    }
    start { "finishing" }
}

private val Failing = createAddon<String>(id = FAILING) {
    intercept(Calls, Setup) { _ -> error(SECRET) }
    start { "failing" }
}

private val IsolatedFailing = createAddon<String>(id = "test.isolated-failing") {
    intercept(Isolated, Call) { _ -> error(SECRET) }
    intercept(Isolated, Call) { subject -> context.mark("survived:$subject") }
    start { "isolated-failing" }
}

private val Recursive = createAddon<Pipeline<String, Trail>>(id = "test.recursive") {
    val calls = declare(Calls)
    intercept(Calls, Call) { subject ->
        val nested = calls.execute(subject, context)
        context.mark(nested.toString())
    }
    start { calls }
}

class PipelinesTest : FunSpec({
    context("an execution") {
        test("runs the interceptors by phase, then by the start of their addons, then by their declaration") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(intercepting(SECOND))
                    install(Owner)
                    install(intercepting(FIRST))
                }
                host.start()
                val trail = Trail()
                val calls = checkNotNull(host.addons.find(Owner))
                calls.execute(SUBJECT, trail) shouldBe PipelineResult.Completed(SUBJECT)
                calls.toString() shouldBe "Pipeline($CALLS, owner=$OWNER)"
                trail.marks.value shouldBe listOf(
                    "$SECOND:setup:$SUBJECT",
                    "$FIRST:setup:$SUBJECT",
                    "$SECOND:call:$SUBJECT",
                    "$SECOND:call-again",
                    "owner:$SUBJECT",
                    "$FIRST:call:$SUBJECT",
                    "$FIRST:call-again",
                )
                host.stop()
            }
        }

        test("hands the interceptors after one the subject it proceeds with") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(Owner)
                    install(Wrapping)
                }
                host.start()
                val trail = Trail()
                val calls = checkNotNull(host.addons.find(Owner))
                calls.execute(SUBJECT, trail) shouldBe PipelineResult.Completed("changed")
                trail.marks.value shouldBe listOf("before", "owner:changed", "after")
                host.stop()
            }
        }

        test("ends when an interceptor finishes it") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(Owner)
                    install(Finishing)
                }
                host.start()
                val trail = Trail()
                val calls = checkNotNull(host.addons.find(Owner))
                calls.execute(SUBJECT, trail) shouldBe PipelineResult.Finished(SUBJECT)
                trail.marks.value shouldBe listOf("finishing:setup:test.finishing")
                host.stop()
            }
        }

        test("is refused while the addon that declared the pipeline does not run") {
            val captured = MutableStateFlow<Pipeline<String, Trail>?>(null)
            val capturing = createAddon<String>(id = OWNER) {
                captured.value = declare(Calls)
                start { OWNER }
            }
            val _ = refusalsOf {
                named()
                install(capturing)
            }
            checkNotNull(captured.value).execute(SUBJECT, Trail()) shouldBe PipelineResult.Unavailable
            withScope { scope ->
                val host = testHost(scope) { install(capturing) }
                val calls = checkNotNull(captured.value)
                calls.execute(SUBJECT, Trail()) shouldBe PipelineResult.Unavailable
                host.start()
                calls.execute(SUBJECT, Trail()) shouldBe PipelineResult.Completed(SUBJECT)
                host.stop()
                calls.execute(SUBJECT, Trail()) shouldBe PipelineResult.Unavailable
            }
        }

        test("skips the interceptors of an addon that does not run yet") {
            withScope { scope ->
                val early = createAddon<PipelineResult<String>>(id = "test.early") {
                    val calls = requires(Owner)
                    start { calls.get().execute(SUBJECT, Trail()) }
                }
                val late = createAddon<String>(id = "test.late") {
                    requires(early)
                    intercept(Calls, Setup) { _ -> finish() }
                    start { "late" }
                }
                val host = testHost(scope) {
                    install(late)
                    install(early)
                    install(Owner)
                }
                host.start()
                host.addons.find(early) shouldBe PipelineResult.Completed(SUBJECT)
                val calls = checkNotNull(host.addons.find(Owner))
                calls.execute(SUBJECT, Trail()) shouldBe PipelineResult.Finished(SUBJECT)
                host.stop()
            }
        }

        test("is refused when executions are nested too deep") {
            withScope { scope ->
                val host = testHost(scope) { install(Recursive) }
                host.start()
                val trail = Trail()
                val calls = checkNotNull(host.addons.find(Recursive))
                calls.execute(SUBJECT, trail) shouldBe PipelineResult.Completed(SUBJECT)
                trail.marks.value.first() shouldBe "TooDeep"
                trail.marks.value.size shouldBe Limits.MAX_PIPELINE_DEPTH
                host.stop()
            }
        }
    }

    context("a failing interceptor") {
        test("ends the execution with the addon, the phase and the class of the cause under Propagate") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, PipelineEvent.TOPIC)
                val host = testHost(scope) {
                    telemetry { events = bus }
                    install(Owner)
                    install(Failing)
                }
                host.start()
                val trail = Trail()
                val calls = checkNotNull(host.addons.find(Owner))
                val failed = PipelineResult.Failed(AddonId(FAILING), Setup, IllegalStateException::class)
                calls.execute(SUBJECT, trail) shouldBe failed
                trail.marks.value shouldBe emptyList()
                val event = recorder.awaitCount(1).single().payload
                event shouldBe PipelineEvent.InterceptorFailed(
                    host = host.identity,
                    pipeline = CALLS,
                    addon = AddonId(FAILING),
                    phase = Setup,
                    cause = IllegalStateException::class,
                )
                host.stop()
            }
        }

        test("is skipped under Isolate and logged without its message") {
            withScope { scope ->
                val logger = RecordingLogger()
                val host = testHost(scope) {
                    this.logger = logger
                    install(IsolatedOwner)
                    install(IsolatedFailing)
                }
                host.start()
                val trail = Trail()
                val isolated = checkNotNull(host.addons.find(IsolatedOwner))
                isolated.execute(SUBJECT, trail) shouldBe PipelineResult.Completed(SUBJECT)
                trail.marks.value shouldBe listOf("survived:$SUBJECT")
                val logged = logger.records.single { record -> record.message == "An interceptor failed" }
                logged.fields.toString().contains(SECRET) shouldBe false
                host.stop()
            }
        }
    }

    context("a host that is built") {
        test("refuses an interceptor of a pipeline no addon declares") {
            refusalsOf {
                named()
                install(intercepting(FIRST))
            } shouldBe List(INTERCEPTORS) { keyOf(FIRST) to ViolationCodes.UNKNOWN_PIPELINE }
        }

        test("refuses a second addon that declares a pipeline of the same name") {
            refusalsOf {
                named()
                install(Owner)
                install(Recursive)
            } shouldBe listOf(keyOf("test.recursive") to ViolationCodes.DUPLICATE_PIPELINE)
        }

        test("refuses an interceptor of a pipeline with other classes") {
            val other = createAddon<String>(id = "test.other") {
                intercept(Other, Call) { _ -> }
                start { "other" }
            }
            refusalsOf {
                named()
                install(Owner)
                install(other)
            } shouldBe listOf(keyOf("test.other") to ViolationCodes.WRONG_PIPELINE_TYPE)
        }

        test("refuses the interceptors beyond the limit of the host") {
            refusalsOf {
                named()
                limits { interceptors = 2 }
                install(Owner)
                install(intercepting(FIRST))
            } shouldBe List(2) { keyOf(FIRST) to ViolationCodes.TOO_MANY_INTERCEPTORS }
        }

        test("refuses the setup of an addon that intercepts a phase the pipeline does not declare") {
            val stray = createAddon<String>(id = "test.stray") {
                intercept(Isolated, Setup) { _ -> }
                start { "stray" }
            }
            refusalsOf {
                named()
                install(IsolatedOwner)
                install(stray)
            } shouldBe listOf(keyOf("test.stray") to ViolationCodes.INVALID_SETUP)
        }
    }
})
