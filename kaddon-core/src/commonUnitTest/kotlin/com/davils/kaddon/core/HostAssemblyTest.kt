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

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonSetup
import com.davils.kaddon.core.addon.Unconfigured
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.extension.extensionPoint
import com.davils.kaddon.core.fixture.Greeting
import com.davils.kaddon.core.fixture.GreetingBuilder
import com.davils.kaddon.core.fixture.keyOf
import com.davils.kaddon.core.fixture.named
import com.davils.kaddon.core.fixture.refusalsOf
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.core.pipeline.PipelinePhase
import com.davils.kaddon.core.pipeline.pipelineDefinition
import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.testing.testHost
import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kore.core.version.SemanticVersion
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val BASE: String = "test.base"
private const val NEEDY: String = "test.needy"
private const val CYCLE_A: String = "test.cycle-a"
private const val CYCLE_B: String = "test.cycle-b"
private const val GREETER: String = "test.greeter"
private const val THROWING: String = "test.throwing"
private const val EAGER: String = "test.eager"
private const val FLOODING: String = "test.flooding"
private const val FLOODED: String = "test.flooded"
private const val STARTLESS: String = "test.startless"
private const val TWICE: String = "test.twice"

private val Base = createAddon<String>(id = BASE) { start { BASE } }

private val Needy = createAddon<String>(id = NEEDY) {
    val base = requires(Base)
    start { NEEDY + base.get() }
}

private val ByIdNeedy = createAddon<String>(id = "test.by-id") {
    val base = requires(AddonId(BASE), String::class)
    start { base.get() }
}

private val Mistaken = createAddon<Int>(id = "test.mistaken") {
    val base = requires(AddonId(BASE), Int::class)
    start { base.get() }
}

private val Greeter = createAddon(id = GREETER, configuration = ::GreetingBuilder) {
    start { configuration.text }
}

private val CycleA: Addon<*, *, String> = createAddon<String>(id = CYCLE_A) {
    requires(CycleB)
    start { CYCLE_A }
}

private val CycleB: Addon<*, *, String> = createAddon<String>(id = CYCLE_B) {
    requires(CycleA)
    start { CYCLE_B }
}

private val Selfish: Addon<*, *, String> = createAddon<String>(id = "test.selfish") {
    requires(Selfish)
    start { "selfish" }
}

private val Startless = createAddon<String>(id = STARTLESS) { }

private val Twice = createAddon<String>(id = TWICE) {
    start { "first" }
    start { "second" }
}

private val Throwing = createAddon<String>(id = THROWING) { error("broken setup") }

private val Eager = createAddon<String>(id = EAGER) {
    val base = requires(Base)
    base.get()
    start { "eager" }
}

private val Flooding = createAddon<String>(id = FLOODING) {
    repeat(Limits.MAX_DECLARATIONS) { start { FLOODING } }
    stop { }
    started { }
    start { FLOODING }
    shutdown { }
    subscribe(HostEvent.TOPIC) { }
    val _ = optional(Base)
    val _ = requires(Base)
    val _ = declare(FloodedPoint)
    extend(FloodedPoint, FLOODING)
    val _ = declare(FloodedPipeline)
    intercept(FloodedPipeline, FloodedPhase) { _ -> }
    uses(Capability(FLOODED))
    health { _ -> HealthStatus.Up }
}

private val FloodedPhase = PipelinePhase("flooded")

private val FloodedPipeline = pipelineDefinition<String, String>(FLOODED) { phase(FloodedPhase) }

private val FloodedPoint = extensionPoint<String>(FLOODED)

private val Twin = createAddon<String>(id = BASE) { start { "twin" } }

private fun numbered(index: Int) = createAddon<Int>(id = "test.addon-$index") { start { index } }

private fun timeoutRefusalsOf(timeout: Duration): List<Pair<String, ViolationCode>> = refusalsOf {
    named()
    timeouts {
        start = timeout
        started = timeout
        stop = timeout
        drain = timeout
        health = timeout
    }
}

class HostAssemblyTest : FunSpec({
    context("the identity") {
        test("is required") {
            refusalsOf { install(Base) } shouldBe listOf("identity" to ViolationCodes.MISSING_IDENTITY)
        }

        test("needs a name and a version") {
            val refusals = refusalsOf { identity { name = "Bad" } }
            refusals shouldBe listOf(
                "identity.name" to ViolationCodes.INVALID_NAME,
                "identity.version" to ViolationCodes.MISSING_VERSION,
            )
        }

        test("hands out its parts") {
            val builder = HostIdentityBuilder(UuidV7.random())
            builder.name = "atlas"
            builder.version = SemanticVersion.parse("2.0.0")
            val identity = builder.build()
            identity.version shouldBe SemanticVersion.parse("2.0.0")
            identity.toString() shouldBe "atlas@${identity.instance}"
        }
    }

    context("the timeouts") {
        test("have their defaults") {
            val timeouts = TimeoutsBuilder().build()
            timeouts.start shouldBe TimeoutsBuilder.DEFAULT_START
            timeouts.started shouldBe TimeoutsBuilder.DEFAULT_STARTED
            timeouts.stop shouldBe TimeoutsBuilder.DEFAULT_STOP
            timeouts.drain shouldBe TimeoutsBuilder.DEFAULT_DRAIN
            timeouts.health shouldBe TimeoutsBuilder.DEFAULT_HEALTH
        }

        test("refuse a timeout that is not positive or longer than the longest") {
            timeoutRefusalsOf(Limits.MAX_TIMEOUT) shouldBe emptyList()
            val expected = listOf("start", "started", "stop", "drain", "health").map { name ->
                "timeouts.$name" to ViolationCodes.INVALID_TIMEOUT
            }
            timeoutRefusalsOf(Duration.ZERO) shouldBe expected
            timeoutRefusalsOf(Limits.MAX_TIMEOUT + 1.milliseconds) shouldBe expected
            timeoutRefusalsOf(Duration.INFINITE) shouldBe expected
        }
    }

    context("the limits") {
        test("have their defaults") {
            val limits = LimitsBuilder().build()
            limits.addons shouldBe LimitsBuilder.DEFAULT_ADDONS
            limits.interceptors shouldBe LimitsBuilder.DEFAULT_INTERCEPTORS
            limits.extensions shouldBe LimitsBuilder.DEFAULT_EXTENSIONS
        }

        test("lie between one and their hard maximum") {
            val refusals = refusalsOf {
                named()
                limits {
                    addons = 0
                    interceptors = Limits.MAX_INTERCEPTORS + 1
                    extensions = Limits.MAX_EXTENSIONS + 1
                }
            }
            refusals shouldBe listOf(
                "limits.addons" to ViolationCodes.INVALID_LIMIT,
                "limits.interceptors" to ViolationCodes.INVALID_LIMIT,
                "limits.extensions" to ViolationCodes.INVALID_LIMIT,
            )
            val inverted = refusalsOf {
                named()
                limits {
                    addons = Limits.MAX_ADDONS + 1
                    interceptors = 0
                    extensions = 0
                }
            }
            inverted shouldBe refusals
        }
    }

    context("the addons") {
        test("start after the addons they require, whatever the order of installation") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(Needy)
                    install(ByIdNeedy)
                    install(Base)
                }
                host.addons.installed shouldBe listOf(AddonId(BASE), AddonId(NEEDY), AddonId("test.by-id"))
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                host.addons.find(Needy) shouldBe NEEDY + BASE
                host.addons.find(ByIdNeedy) shouldBe BASE
                host.stop()
            }
        }

        test("fail to start when an addon they require by id provides an instance of another class") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(Mistaken)
                    install(Base)
                }
                val expected = StartFailure.AddonFailed(AddonId("test.mistaken"), IllegalStateException::class)
                host.start() shouldBe Outcome.Failure(expected)
                host.stop()
            }
        }

        test("report a configuration that is invalid under the id of the addon and leave the addon out") {
            val refusals = refusalsOf {
                named()
                install(Greeter) { text = " " }
            }
            refusals shouldBe listOf("${keyOf(GREETER)}.text" to Greeting.BLANK)
        }

        test("report an addon that is installed twice or shares its id") {
            refusalsOf {
                named()
                install(Base)
                install(Base)
            } shouldBe listOf(keyOf(BASE) to ViolationCodes.DUPLICATE_ADDON)
            refusalsOf {
                named()
                install(Base)
                install(Twin)
            } shouldBe listOf(keyOf(BASE) to ViolationCodes.DUPLICATE_ADDON)
        }

        test("report a required addon that is not installed") {
            val refusals = refusalsOf {
                named()
                install(Needy)
            }
            refusals shouldBe listOf(keyOf(NEEDY) to ViolationCodes.MISSING_ADDON)
        }

        test("report every addon of a cycle") {
            val refusals = refusalsOf {
                named()
                install(CycleA)
                install(CycleB)
                install(Selfish)
            }
            refusals shouldContainExactlyInAnyOrder listOf(
                keyOf(CYCLE_A) to ViolationCodes.ADDON_CYCLE,
                keyOf(CYCLE_B) to ViolationCodes.ADDON_CYCLE,
                keyOf("test.selfish") to ViolationCodes.ADDON_CYCLE,
            )
        }

        test("report a setup without a start, with two starts, one that fails and one that reaches an addon") {
            val refusals = refusalsOf {
                named()
                install(Base)
                install(Startless)
                install(Twice)
                install(Throwing)
                install(Eager)
            }
            refusals shouldContainExactlyInAnyOrder listOf(
                keyOf(STARTLESS) to ViolationCodes.INVALID_SETUP,
                keyOf(TWICE) to ViolationCodes.INVALID_SETUP,
                keyOf(THROWING) to ViolationCodes.INVALID_SETUP,
                keyOf(EAGER) to ViolationCodes.INVALID_SETUP,
            )
        }

        test("report a setup that records more than the most declarations") {
            val refusals = refusalsOf {
                named()
                install(Flooding)
            }
            refusals shouldContainExactlyInAnyOrder listOf(
                keyOf(FLOODING) to ViolationCodes.TOO_MANY_DECLARATIONS,
                keyOf(FLOODING) to ViolationCodes.INVALID_SETUP,
            )
        }

        test("are refused beyond the limit before any setup runs") {
            val refusals = refusalsOf {
                named()
                limits { addons = 2 }
                repeat(times = 3) { index -> install(numbered(index)) }
            }
            refusals shouldBe listOf("addons" to ViolationCodes.TOO_MANY_ADDONS)
        }

        test("are accepted up to the limit") {
            val refusals = refusalsOf {
                named()
                repeat(LimitsBuilder.DEFAULT_ADDONS) { index -> install(numbered(index)) }
            }
            refusals shouldBe emptyList()
        }

        test("need a valid id") {
            shouldThrow<IllegalArgumentException> { createAddon<String>(id = "Bad Id") { start { "" } } }
        }
    }

    context("a description") {
        test("throws every problem at once") {
            withScope { scope ->
                val refusal = shouldThrow<ValidationException> { kaddon(scope = scope) { install(Needy) } }
                refusal.report.errors.map { violation -> violation.code } shouldContainExactlyInAnyOrder listOf(
                    ViolationCodes.MISSING_IDENTITY,
                )
            }
        }

        test("shows its identity and its addons") {
            val builder = HostBuilder(UuidV7.random())
            builder.named()
            builder.install(Base)
            val configuration = builder.build()
            configuration.addonIds shouldBe listOf(AddonId(BASE))
            val identity = configuration.identity
            configuration.toString() shouldBe "HostConfiguration(identity=$identity, addons=[$BASE])"
            configuration.timeouts shouldBe TimeoutsBuilder().build()
            configuration.limits shouldBe LimitsBuilder().build()
            Base.toString() shouldBe "Addon($BASE)"
        }

        test("is sealed once it was built") {
            val builder = HostBuilder(UuidV7.random())
            builder.named()
            val _ = builder.build()
            shouldThrow<IllegalStateException> { builder.install(Base) }
            shouldThrow<IllegalStateException> { builder.shutdown = null }
        }

        test("refuses a declaration of an addon once its setup ran") {
            val captured = MutableStateFlow<AddonSetup<Unconfigured, String>?>(null)
            val capturing = createAddon<String>(id = "test.capturing") {
                captured.value = this
                start { "capturing" }
            }
            val _ = refusalsOf {
                named()
                install(capturing)
            }
            val setup = checkNotNull(captured.value)
            shouldThrow<IllegalStateException> { setup.started { } }
            setup.toString() shouldBe "AddonSetup(test.capturing)"
        }
    }
})
