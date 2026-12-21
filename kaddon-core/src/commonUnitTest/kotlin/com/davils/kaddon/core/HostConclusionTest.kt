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
import com.davils.kaddon.core.fixture.ForeignContext
import com.davils.kaddon.core.fixture.refusedCodesOf
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.testing.LifecyclePhase
import com.davils.kaddon.testing.LifecycleRecorder
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.RecordingTracer
import com.davils.kaddon.testing.concludingAddon
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.recordingAddon
import com.davils.kaddon.testing.testHost
import com.davils.kollect.core.trace.SpanOutcome
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kore.kheck.LoggerName
import com.davils.kore.kheck.record.LogValue
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.milliseconds

private const val FIRST: String = "test.first"
private const val SECOND: String = "test.second"
private const val CONCLUDING: String = "test.concluding"
private const val LATER: String = "test.later"
private const val LATE: String = "test.late"
private const val REASONING: String = "test.reasoning"
private const val REASON: String = "instance.handoff"
private const val START_SPAN: String = "kaddon.addon.start"
private const val CONCLUDED_MESSAGE: String = "An addon concluded the start of the host"

private const val SECRET: String = "s3cret"

private val INVALID_REASONS: List<String> = listOf(
    "",
    "Instance.Handoff",
    "instance handoff $SECRET",
    "instance..$SECRET",
    "$SECRET.".repeat(16),
    "/home/$SECRET",
    "a".repeat(Limits.MAX_NAME_LENGTH + 1),
)

private val hostLogger: LoggerName = LoggerName.ROOT.child("kaddon.host")

private val concluded: HostOutcome.Concluded = HostOutcome.Concluded(addon = AddonId(CONCLUDING), reason = REASON)

private fun HostBuilder.installChain(recorder: LifecycleRecorder) {
    val first = recordingAddon(FIRST, recorder)
    val second = recordingAddon(SECOND, recorder, first)
    val concluding = concludingAddon(CONCLUDING, recorder, REASON, second)
    install(recordingAddon(LATER, recorder, concluding))
    install(concluding)
    install(second)
    install(first)
}

private fun concludingTwice(codes: CompletableDeferred<List<ViolationCode>>) = createAddon<String>(id = CONCLUDING) {
    start {
        conclude(REASON)
        codes.complete(refusedCodesOf { conclude(REASON) })
        CONCLUDING
    }
}

private fun refusingReason(reason: String, refusal: CompletableDeferred<ValidationException>) =
    createAddon<String>(id = REASONING) {
        start {
            refusal.complete(shouldThrow<ValidationException> { conclude(reason) })
            REASONING
        }
    }

private fun concludingLate(codes: MutableStateFlow<List<List<ViolationCode>>>) = createAddon<AddonContext>(id = LATE) {
    start { this }
    started { codes.update { found -> found + listOf(refusedCodesOf { conclude(REASON) }) } }
    stop { _ -> codes.update { found -> found + listOf(refusedCodesOf { conclude(REASON) }) } }
}

private fun concludingForeign(codes: CompletableDeferred<List<ViolationCode>>) = createAddon<String>(id = CONCLUDING) {
    start {
        val foreign = ForeignContext(this)
        codes.complete(refusedCodesOf { foreign.conclude(REASON) })
        CONCLUDING
    }
}

private val ConcludingThenFailing = createAddon<String>(id = CONCLUDING) {
    start {
        conclude(REASON)
        error("cannot finish the start")
    }
}

private val ConcludingTwiceUnchecked = createAddon<String>(id = CONCLUDING) {
    start {
        conclude(REASON)
        conclude(REASON)
        CONCLUDING
    }
}

private val ConcludingThenSlow = createAddon<String>(id = CONCLUDING) {
    start {
        conclude(REASON)
        awaitCancellation()
    }
}

class HostConclusionTest : FunSpec({
    context("a concluded start") {
        test("starts no later addon, runs no work after the start and stops the started addons in reverse order") {
            withScope { scope ->
                val recorder = LifecycleRecorder()
                val host = testHost(scope) { installChain(recorder) }
                host.start() shouldBe Outcome.Success(concluded)
                host.state.value shouldBe HostState.Stopped
                val started = listOf(AddonId(FIRST), AddonId(SECOND), AddonId(CONCLUDING))
                recorder.idsIn(LifecyclePhase.Start) shouldBe started
                recorder.idsIn(LifecyclePhase.Started) shouldBe emptyList()
                recorder.idsIn(LifecyclePhase.Stop) shouldBe started.asReversed()
                host.handles.value.map { handle -> handle.id to handle.state.value } shouldBe listOf(
                    AddonId(FIRST) to AddonState.Stopped,
                    AddonId(SECOND) to AddonState.Stopped,
                    AddonId(CONCLUDING) to AddonState.Stopped,
                    AddonId(LATER) to AddonState.Installed,
                )
                host.addons.running shouldBe emptyList()
                val _ = host.stop()
            }
        }

        test("is no failure and publishes the conclusion instead of a failed start") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val events = recorderOf(scope, bus, HostEvent.TOPIC)
                val host = testHost(scope) {
                    telemetry { this.events = bus }
                    installChain(LifecycleRecorder())
                }
                val outcome = host.start()
                outcome.failureOrNull() shouldBe null
                outcome.getOrNull() shouldNotBe HostOutcome.Running
                val expected = HostEvent.Concluded(host = host.identity, addon = AddonId(CONCLUDING), reason = REASON)
                events.awaitCount(1).single().payload shouldBe expected
                val _ = host.stop()
            }
        }

        test("leaves a host that reports its health, refuses changes and shuts down cleanly") {
            withScope { scope ->
                val host = testHost(scope) { installChain(LifecycleRecorder()) }
                host.start() shouldBe Outcome.Success(concluded)
                val health = host.health()
                health.status shouldBe HealthStatus.Down
                health.addons.map { addon -> addon.state } shouldBe listOf(
                    AddonState.Stopped,
                    AddonState.Stopped,
                    AddonState.Stopped,
                    AddonState.Installed,
                )
                host.start() shouldBe Outcome.Failure(StartFailure.AlreadyStarted)
                host.load(recordingAddon(LATE, LifecycleRecorder())) shouldBe Outcome.Failure(LoadFailure.NotRunning)
                val report = host.stop()
                report.isClean shouldBe true
                host.state.value shouldBe HostState.Stopped
            }
        }

        test("traces the conclusion on the start of the addon and logs its addon and reason") {
            withScope { scope ->
                val logger = RecordingLogger()
                val tracer = RecordingTracer()
                val host = testHost(scope) {
                    this.logger = logger
                    telemetry { this.tracer = tracer }
                    installChain(LifecycleRecorder())
                }
                host.start() shouldBe Outcome.Success(concluded)
                val started = tracer.spans.filter { span -> span.operation == START_SPAN }
                started.map { span -> span.attributes["kaddon.addon"] } shouldBe listOf(FIRST, SECOND, CONCLUDING)
                started.map { span -> span.attributes["kaddon.concluded"] } shouldBe listOf(null, null, "true")
                started.last().attributes["kaddon.reason"] shouldBe REASON
                started.last().outcome shouldBe SpanOutcome.Ok
                val records = logger.records.filter { record -> record.logger == hostLogger }
                val record = records.single { found -> found.message == CONCLUDED_MESSAGE }
                record.fields["addon"] shouldBe LogValue.Text(CONCLUDING)
                record.fields["reason"] shouldBe LogValue.Text(REASON)
                records.none { found -> found.message == "The host failed to start" } shouldBe true
                val _ = host.stop()
            }
        }

        test("ends a run with the report of the shutdown it starts at once") {
            withScope { scope ->
                val host = testHost(scope) { installChain(LifecycleRecorder()) }
                val report = host.run().getOrNull()
                report?.isClean shouldBe true
                host.state.value shouldBe HostState.Stopped
            }
        }
    }

    context("a conclusion that cannot take effect") {
        test("gives way to a start that fails after it") {
            withScope { scope ->
                val host = testHost(scope) { install(ConcludingThenFailing) }
                host.start() shouldBe Outcome.Failure(
                    StartFailure.AddonFailed(AddonId(CONCLUDING), IllegalStateException::class),
                )
                host.state.value shouldBe HostState.Failed
                val _ = host.stop()
            }
        }

        test("gives way to a start that runs out of time") {
            withScope { scope ->
                val host = testHost(scope) {
                    timeouts { start = 20.milliseconds }
                    install(ConcludingThenSlow)
                }
                val expected = StartFailure.TimedOut(AddonId(CONCLUDING), StartPhase.Start, 20.milliseconds)
                host.start() shouldBe Outcome.Failure(expected)
                host.state.value shouldBe HostState.Failed
                val _ = host.stop()
            }
        }

        test("fails the start when a refused call is not caught") {
            withScope { scope ->
                val host = testHost(scope) { install(ConcludingTwiceUnchecked) }
                host.start() shouldBe Outcome.Failure(
                    StartFailure.AddonFailed(AddonId(CONCLUDING), ValidationException::class),
                )
                host.state.value shouldBe HostState.Failed
                val _ = host.stop()
            }
        }
    }

    context("conclude") {
        test("is refused the second time in one start, which stays concluded") {
            withScope { scope ->
                val codes = CompletableDeferred<List<ViolationCode>>()
                val host = testHost(scope) { install(concludingTwice(codes)) }
                host.start() shouldBe Outcome.Success(concluded)
                codes.await() shouldBe listOf(ViolationCodes.ALREADY_CONCLUDED)
                val _ = host.stop()
            }
        }

        test("is refused after the start, in the work after the start and in a stop") {
            withScope { scope ->
                val codes = MutableStateFlow(emptyList<List<ViolationCode>>())
                val late = concludingLate(codes)
                val host = testHost(scope) { install(late) }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                val context = checkNotNull(host.addons.find(late))
                val afterStart = refusedCodesOf { context.conclude(REASON) }
                afterStart shouldBe listOf(ViolationCodes.CONCLUDE_OUTSIDE_START)
                host.state.value shouldBe HostState.Running
                val _ = host.stop()
                codes.value shouldBe listOf(
                    listOf(ViolationCodes.CONCLUDE_OUTSIDE_START),
                    listOf(ViolationCodes.CONCLUDE_OUTSIDE_START),
                )
            }
        }

        test("is refused while an addon is loaded into a running host, which keeps running") {
            withScope { scope ->
                val host = testHost(scope) { install(recordingAddon(FIRST, LifecycleRecorder())) }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                val loaded = host.load(concludingAddon(CONCLUDING, LifecycleRecorder(), REASON))
                val failure = loaded.failureOrNull().shouldBeInstanceOf<LoadFailure.StartFailed>()
                failure.failure shouldBe StartFailure.AddonFailed(AddonId(CONCLUDING), ValidationException::class)
                host.state.value shouldBe HostState.Running
                host.addons.running shouldBe listOf(AddonId(FIRST))
                val _ = host.stop()
            }
        }

        test("refuses a reason that is no code without concluding the start or showing the reason") {
            INVALID_REASONS.forEach { reason ->
                withScope { scope ->
                    val refusal = CompletableDeferred<ValidationException>()
                    val host = testHost(scope) { install(refusingReason(reason, refusal)) }
                    host.start() shouldBe Outcome.Success(HostOutcome.Running)
                    val refused = refusal.await()
                    refused.report.errors.map { violation -> violation.code } shouldBe
                        listOf(ViolationCodes.INVALID_REASON)
                    refused.message.contains(SECRET) shouldBe false
                    val _ = host.stop()
                }
            }
        }

        test("accepts a reason of the longest length") {
            withScope { scope ->
                val reason = "a".repeat(Limits.MAX_NAME_LENGTH)
                val host = testHost(scope) { install(concludingAddon(CONCLUDING, LifecycleRecorder(), reason)) }
                host.start() shouldBe Outcome.Success(HostOutcome.Concluded(AddonId(CONCLUDING), reason))
                val _ = host.stop()
            }
        }

        test("is refused on a context the host did not create") {
            withScope { scope ->
                val codes = CompletableDeferred<List<ViolationCode>>()
                val host = testHost(scope) { install(concludingForeign(codes)) }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                codes.await() shouldBe listOf(ViolationCodes.CONCLUDE_OUTSIDE_START)
                val _ = host.stop()
            }
        }
    }

    context("the outcome of a start") {
        test("shows how the host started and compares a conclusion by its addon and reason") {
            HostOutcome.Running.toString() shouldBe "Running"
            concluded shouldBe HostOutcome.Concluded(AddonId(CONCLUDING), REASON)
            concluded.hashCode() shouldBe HostOutcome.Concluded(AddonId(CONCLUDING), REASON).hashCode()
            concluded shouldNotBe HostOutcome.Concluded(AddonId(FIRST), REASON)
            concluded shouldNotBe HostOutcome.Concluded(AddonId(CONCLUDING), "instance.other")
            concluded.equals(REASON) shouldBe false
            concluded.toString() shouldBe "Concluded(addon=$CONCLUDING, reason=$REASON)"
        }

        test("is published as an event that compares the host, the addon and the reason") {
            withScope { scope ->
                val identity = testHost(scope) {}.identity
                val event = HostEvent.Concluded(host = identity, addon = AddonId(CONCLUDING), reason = REASON)
                event shouldBe HostEvent.Concluded(identity, AddonId(CONCLUDING), REASON)
                event.hashCode() shouldBe HostEvent.Concluded(identity, AddonId(CONCLUDING), REASON).hashCode()
                event shouldNotBe HostEvent.Concluded(identity, AddonId(FIRST), REASON)
                event shouldNotBe HostEvent.Concluded(identity, AddonId(CONCLUDING), "instance.other")
                event shouldNotBe HostEvent.Stopped(identity)
                event.toString() shouldBe "Concluded(host=$identity, addon=$CONCLUDING, reason=$REASON)"
            }
        }
    }
})
