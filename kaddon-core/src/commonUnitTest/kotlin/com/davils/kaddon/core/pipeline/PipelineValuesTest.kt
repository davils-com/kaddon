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

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.HostIdentityBuilder
import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.fixture.Trail
import com.davils.kaddon.core.fixture.checkEquality
import com.davils.kaddon.core.internal.Execution
import com.davils.kaddon.core.internal.Leases
import com.davils.kaddon.core.internal.Step
import com.davils.kaddon.core.internal.TypedCall
import com.davils.konfetti.core.TopicKey
import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.version.SemanticVersion
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.reflect.KClass

private const val CALLS: String = "test.calls"
private const val SUBJECT: String = "request"

private const val SETUP: String = "setup"

private val Setup = PipelinePhase(SETUP)
private val Call = PipelinePhase("call")
private val one: AddonId = AddonId("test.one")
private val two: AddonId = AddonId("test.two")

private val Calls = pipelineDefinition<String, Trail>(CALLS) {
    phase(Setup)
    phase(Call)
}

private fun hostNamed(name: String) = HostIdentityBuilder(UuidV7.random()).let { builder ->
    builder.name = name
    builder.version = SemanticVersion.parse("1.0.0")
    builder.build()
}

private fun failureOf(
    host: HostIdentity,
    pipeline: String = CALLS,
    addon: AddonId = one,
    phase: PipelinePhase = Call,
    cause: KClass<out Throwable> = IllegalStateException::class,
) = PipelineEvent.InterceptorFailed(host = host, pipeline = pipeline, addon = addon, phase = phase, cause = cause)

class PipelineValuesTest : FunSpec({
    context("a phase") {
        test("has a dotted lower-case name") {
            Setup.name shouldBe SETUP
            Setup.toString() shouldBe SETUP
            shouldThrow<IllegalArgumentException> { PipelinePhase("Setup") }
        }
    }

    context("a definition") {
        test("has a name, phases, classes and a failure policy") {
            Calls.name shouldBe CALLS
            Calls.phases shouldBe listOf(Setup, Call)
            Calls.subjectType shouldBe String::class
            Calls.contextType shouldBe Trail::class
            Calls.failurePolicy shouldBe FailurePolicy.Propagate
            Calls.toString() shouldBe "PipelineDefinition($CALLS, phases=[setup, call])"
        }

        test("refuses a name that is not valid and phases that are missing, repeated or too many") {
            val invalid = shouldThrow<ValidationException> {
                pipelineDefinition<String, Trail>("Calls") { phase(Call) }
            }
            val errors = invalid.report.errors
            errors.single().code shouldBe ViolationCodes.INVALID_NAME
            val phaseLists = listOf(
                emptyList(),
                listOf(Call, Call),
                List(Limits.MAX_PHASES + 1) { index -> PipelinePhase("phase-$index") },
            )
            phaseLists.forEach { phases ->
                val refused = shouldThrow<ValidationException> {
                    pipelineDefinition<String, Trail>(CALLS) { phases.forEach(::phase) }
                }
                val phaseErrors = refused.report.errors
                phaseErrors.single().code shouldBe ViolationCodes.INVALID_PHASES
            }
        }

        test("cannot be changed once it was built") {
            val builder = PipelineDefinitionBuilder(CALLS, String::class, Trail::class)
            builder.phase(Call)
            val _ = builder.build()
            shouldThrow<IllegalStateException> { builder.phase(Setup) }
            shouldThrow<IllegalStateException> { builder.failurePolicy = FailurePolicy.Isolate }
        }

        test("checks a subject and a context against its classes") {
            Calls.subjectOf(SUBJECT) shouldBe SUBJECT
            shouldThrow<IllegalStateException> { Calls.subjectOf(1) }
            shouldThrow<IllegalStateException> { Calls.contextOf(SUBJECT) }
        }
    }

    context("a call") {
        test("shows its pipeline, its addon and its phase and checks what it reads") {
            val step = Step(addon = one, phase = Call, origin = EmptyCoroutineContext, leases = Leases()) { _, _ -> }
            val execution = Execution(
                steps = emptyList(),
                subject = 1,
                context = Trail(),
                policy = FailurePolicy.Propagate,
                onFailure = { _, _ -> },
            )
            val call = TypedCall(execution = execution, definition = Calls, step = step)
            call.toString() shouldBe "PipelineCall($CALLS, addon=test.one, phase=call)"
            shouldThrow<IllegalStateException> { call.subject }
        }
    }

    context("the results") {
        test("are equal by their content and never show a subject") {
            checkEquality(
                PipelineResult.Completed(SUBJECT),
                PipelineResult.Completed(SUBJECT),
                PipelineResult.Completed("other"),
                PipelineResult.Finished(SUBJECT),
            )
            checkEquality(
                PipelineResult.Finished(SUBJECT),
                PipelineResult.Finished(SUBJECT),
                PipelineResult.Finished("other"),
            )
            checkEquality(
                PipelineResult.Failed(one, Call, IllegalStateException::class),
                PipelineResult.Failed(one, Call, IllegalStateException::class),
                PipelineResult.Failed(two, Call, IllegalStateException::class),
                PipelineResult.Failed(one, Setup, IllegalStateException::class),
                PipelineResult.Failed(one, Call, IllegalArgumentException::class),
            )
            PipelineResult.Completed(SUBJECT).toString() shouldBe "Completed"
            PipelineResult.Finished(SUBJECT).toString() shouldBe "Finished"
            PipelineResult.Failed(one, Call, IllegalStateException::class).toString() shouldBe
                "Failed(addon=test.one, phase=call, cause=IllegalStateException)"
            PipelineResult.TooDeep.toString() shouldBe "TooDeep"
            PipelineResult.Unavailable.toString() shouldBe "Unavailable"
        }
    }

    context("the events of pipelines") {
        test("are equal by their content and show the class of the cause") {
            val atlas = hostNamed("atlas")
            val beacon = hostNamed("beacon")
            val failed = failureOf(atlas)
            checkEquality(
                failed,
                failureOf(atlas),
                failureOf(beacon),
                failureOf(atlas, pipeline = "test.other"),
                failureOf(atlas, addon = two),
                failureOf(atlas, phase = Setup),
                failureOf(atlas, cause = IllegalArgumentException::class),
            )
            failed.toString() shouldBe
                "InterceptorFailed(host=$atlas, pipeline=$CALLS, addon=test.one, phase=call, cause=IllegalStateException)"
            PipelineEvent.TOPIC.toString() shouldBe TopicKey<PipelineEvent>("kaddon.pipeline").toString()
        }
    }
})
