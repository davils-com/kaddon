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
import com.davils.kaddon.core.addon.SettingsProvider
import com.davils.kaddon.core.addon.Unconfigured
import com.davils.kaddon.core.addon.UnconfiguredBuilder
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.checkEquality
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.internal.LiveSlot
import com.davils.kaddon.core.internal.Offering
import com.davils.kaddon.core.internal.Slot
import com.davils.kaddon.core.internal.nameOf
import com.davils.kaddon.core.service.GrantPolicy
import com.davils.kaddon.testing.testHost
import com.davils.knot.failure.failures
import com.davils.kollect.core.meterRegistry
import com.davils.kollect.core.trace.Tracer
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.random.Entropy
import com.davils.kore.core.random.SecureEntropy
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.kheck.Logger
import com.davils.kore.testing.TestClock
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

private const val VERSION: String = "1.4.0"
private const val ATLAS: String = "atlas"
private const val FIRST: String = "019ad1e0-0000-7000-8000-000000000001"
private const val SECOND: String = "019ad1e0-0000-7000-8000-000000000002"

private val one: AddonId = AddonId("test.one")
private val two: AddonId = AddonId("test.two")

private val Lonely = createAddon<String>(id = "test.lonely") { start { "lonely" } }

private fun identityOf(name: String, instance: String = FIRST, version: String = VERSION): HostIdentity {
    val builder = HostIdentityBuilder(UuidV7.parse(instance))
    builder.name = name
    builder.version = SemanticVersion.parse(version)
    return builder.build()
}

private fun timeoutsOf(seconds: Int, last: Int = seconds): Timeouts = Timeouts(
    start = seconds.seconds,
    started = seconds.seconds,
    stop = seconds.seconds,
    drain = seconds.seconds,
    health = last.seconds,
)

class HostValuesTest : FunSpec({
    val atlas = identityOf(ATLAS)
    val beacon = identityOf("beacon")

    context("the identity") {
        test("is described by its name and its version") {
            val builder = HostIdentityBuilder(UuidV7.parse(FIRST))
            builder.version shouldBe null
            builder.version = SemanticVersion.parse(VERSION)
            builder.version shouldBe SemanticVersion.parse(VERSION)
        }

        test("is equal by its name, its version and its instance") {
            checkEquality(
                atlas,
                identityOf(ATLAS),
                beacon,
                identityOf(ATLAS, version = "2.0.0"),
                identityOf(ATLAS, instance = SECOND),
            )
        }
    }

    context("the events of a host") {
        test("are equal by their host and their content") {
            checkEquality(
                HostEvent.Started(atlas, listOf(one)),
                HostEvent.Started(atlas, listOf(one)),
                HostEvent.Started(beacon, listOf(one)),
                HostEvent.Started(atlas, listOf(two)),
            )
            HostEvent.Started(atlas, listOf(one)).toString() shouldBe "Started(host=$atlas, addons=[test.one])"
            val failed = HostEvent.StartFailed(atlas, StartFailure.AlreadyStarted)
            checkEquality(
                failed,
                HostEvent.StartFailed(atlas, StartFailure.AlreadyStarted),
                HostEvent.StartFailed(beacon, StartFailure.AlreadyStarted),
                HostEvent.StartFailed(atlas, StartFailure.ShuttingDown),
            )
            failed.toString() shouldBe "StartFailed(host=$atlas, failure=AlreadyStarted)"
            checkEquality(HostEvent.Stopping(atlas), HostEvent.Stopping(atlas), HostEvent.Stopping(beacon))
            HostEvent.Stopping(atlas).toString() shouldBe "Stopping(host=$atlas)"
            checkEquality(HostEvent.Stopped(atlas), HostEvent.Stopped(atlas), HostEvent.Stopped(beacon))
            HostEvent.Stopped(atlas).toString() shouldBe "Stopped(host=$atlas)"
        }
    }

    context("the events of an addon") {
        test("are equal by their host, their addon and their content") {
            val simple = listOf(
                { host: HostIdentity, addon: AddonId -> AddonEvent.Loaded(host, addon) },
                { host: HostIdentity, addon: AddonId -> AddonEvent.Started(host, addon) },
                { host: HostIdentity, addon: AddonId -> AddonEvent.StartFailed(host, addon) },
                { host: HostIdentity, addon: AddonId -> AddonEvent.Recovered(host, addon) },
                { host: HostIdentity, addon: AddonId -> AddonEvent.Stopping(host, addon) },
                { host: HostIdentity, addon: AddonId -> AddonEvent.Unloaded(host, addon) },
            )
            simple.forEach { make ->
                checkEquality(make(atlas, one), make(atlas, one), make(beacon, one), make(atlas, two))
                val event = make(atlas, one)
                event.toString() shouldBe "${nameOf(event::class)}(host=$atlas, addon=test.one)"
            }
            checkEquality(
                AddonEvent.Failed(atlas, one, IllegalStateException::class),
                AddonEvent.Failed(atlas, one, IllegalStateException::class),
                AddonEvent.Failed(beacon, one, IllegalStateException::class),
                AddonEvent.Failed(atlas, two, IllegalStateException::class),
                AddonEvent.Failed(atlas, one, IllegalArgumentException::class),
            )
            checkEquality(
                AddonEvent.Stopped(atlas, one, isClean = true),
                AddonEvent.Stopped(atlas, one, isClean = true),
                AddonEvent.Stopped(beacon, one, isClean = true),
                AddonEvent.Stopped(atlas, two, isClean = true),
                AddonEvent.Stopped(atlas, one, isClean = false),
            )
            AddonEvent.Stopped(atlas, one, isClean = false).toString() shouldBe
                "Stopped(host=$atlas, addon=test.one, isClean=false)"
        }
    }

    context("the failures of a start") {
        test("are equal by their addon and their content") {
            checkEquality(
                StartFailure.AddonFailed(one, IllegalStateException::class),
                StartFailure.AddonFailed(one, IllegalStateException::class),
                StartFailure.AddonFailed(two, IllegalStateException::class),
                StartFailure.AddonFailed(one, IllegalArgumentException::class),
            )
            checkEquality(
                StartFailure.TimedOut(one, StartPhase.Start, 1.seconds),
                StartFailure.TimedOut(one, StartPhase.Start, 1.seconds),
                StartFailure.TimedOut(two, StartPhase.Start, 1.seconds),
                StartFailure.TimedOut(one, StartPhase.Started, 1.seconds),
                StartFailure.TimedOut(one, StartPhase.Start, 2.seconds),
            )
            StartFailure.TimedOut(one, StartPhase.Start, 1.seconds).toString() shouldBe
                "TimedOut(addon=test.one, phase=Start, timeout=1s)"
            checkEquality(
                StartFailure.ShutdownRefused(one),
                StartFailure.ShutdownRefused(one),
                StartFailure.ShutdownRefused(two),
            )
            StartFailure.ShutdownRefused(one).toString() shouldBe "ShutdownRefused(addon=test.one)"
            StartFailure.AlreadyStarted.toString() shouldBe "AlreadyStarted"
            StartFailure.ShuttingDown.toString() shouldBe "ShuttingDown"
        }

        test("name a cause without a class name in general terms") {
            val anonymous = object : RuntimeException() {}
            nameOf(anonymous::class) shouldBe "Throwable"
        }
    }

    context("the timeouts and the limits") {
        test("are equal by their values") {
            checkEquality(timeoutsOf(1), timeoutsOf(1), timeoutsOf(2), timeoutsOf(seconds = 1, last = 2))
            timeoutsOf(1).toString() shouldBe "Timeouts(start=1s, started=1s, stop=1s, drain=1s, health=1s)"
            val limits = HostLimits(addons = 1, interceptors = 2, extensions = 3)
            checkEquality(
                limits,
                HostLimits(addons = 1, interceptors = 2, extensions = 3),
                HostLimits(addons = 2, interceptors = 2, extensions = 3),
                HostLimits(addons = 1, interceptors = 3, extensions = 3),
                HostLimits(addons = 1, interceptors = 2, extensions = 4),
            )
            limits.toString() shouldBe "HostLimits(addons=1, interceptors=2, extensions=3)"
        }
    }

    context("the telemetry") {
        test("is handed to the host as described") {
            withScope { scope ->
                val clock = TestClock(Instant.fromEpochSeconds(0))
                val time = TestTimeSource()
                val registry = meterRegistry()
                val fixed = Entropy { 0L }
                val random = createAddon(id = "test.random") { start { Triple(entropy, this.clock, timeSource) } }
                val host = testHost(scope) {
                    telemetry {
                        meters = registry
                        tracer = Tracer.None
                        this.clock = clock
                        timeSource = time
                        entropy = fixed
                    }
                    install(random)
                }
                host.meters shouldBeSameInstanceAs registry
                host.timeSource shouldBeSameInstanceAs time
                host.start()
                val (entropy, handed, source) = checkNotNull(host.addons.find(random))
                entropy shouldBeSameInstanceAs fixed
                handed shouldBeSameInstanceAs clock
                source shouldBeSameInstanceAs time
                val handle = host.handles.value.single()
                handle.toString() shouldBe "AddonHandle(test.random, Running)"
                host.addons.isRunning(Lonely) shouldBe false
                host.stop()
                TelemetryBuilder().entropy shouldBeSameInstanceAs SecureEntropy
            }
        }

        test("shows only whether a bus, a registry and a failure handler were handed in") {
            val builder = TelemetryBuilder()
            builder.events shouldBe null
            builder.meters shouldBe null
            builder.failures shouldBe null
            builder.tracer shouldBe Tracer.None
            builder.build().toString() shouldBe "Telemetry(events=false, meters=false, failures=false)"
            val registered = TelemetryBuilder()
            registered.meters = meterRegistry()
            registered.build().toString() shouldBe "Telemetry(events=false, meters=true, failures=false)"
            withScope { scope ->
                failures(scope).use { handler ->
                    val handled = TelemetryBuilder()
                    handled.failures = handler
                    handled.events = testEventBus(scope)
                    handled.build().toString() shouldBe "Telemetry(events=true, meters=false, failures=true)"
                }
            }
        }
    }

    context("the scope of a host") {
        test("is a child of the scope the host was given and ends with it") {
            val parent = CoroutineScope(SupervisorJob())
            val host = testHost(parent) { install(Lonely) }
            val job = checkNotNull(host.scope.coroutineContext[Job])
            val parentJob = checkNotNull(parent.coroutineContext[Job])
            (job in parentJob.children) shouldBe true
            host.timeSource shouldBeSameInstanceAs TimeSource.Monotonic
            parent.cancel()
            job.join()
            job.isCancelled shouldBe true
        }
    }

    context("a configuration that is not valid") {
        test("has no identity and no addons") {
            val builder = HostBuilder(UuidV7.random())
            builder.shutdown shouldBe null
            builder.validate().isValid shouldBe false
            val configuration = HostConfiguration(
                declaredIdentity = null,
                isIdentityDeclared = false,
                telemetry = TelemetryBuilder().build(),
                timeouts = TimeoutsBuilder().build(),
                limits = LimitsBuilder().build(),
                shutdown = null,
                logger = Logger.None,
                settings = SettingsProvider.Empty,
                offering = Offering(grants = GrantPolicy.DenyAll, services = emptyList()),
                installations = emptyList(),
            )
            configuration.addonIds shouldBe emptyList()
            configuration.toString() shouldBe "HostConfiguration(identity=missing, addons=[])"
            shouldThrow<IllegalStateException> { configuration.identity }
        }
    }

    context("the parts of an addon") {
        test("show what they are") {
            Unconfigured.toString() shouldBe "Unconfigured"
            UnconfiguredBuilder().build() shouldBeSameInstanceAs Unconfigured
            val slot = Slot(one) { _ -> null as String? }
            slot.toString() shouldBe "Dependency(test.one)"
            shouldThrow<IllegalStateException> { slot.get() }
            val live = LiveSlot(Lonely)
            live.toString() shouldBe "Dependency(test.lonely?)"
            shouldThrow<IllegalStateException> { live.get() }
        }
    }
})
