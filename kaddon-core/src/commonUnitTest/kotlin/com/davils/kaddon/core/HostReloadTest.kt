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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.BASE
import com.davils.kaddon.core.fixture.Base
import com.davils.kaddon.core.fixture.CallPhase
import com.davils.kaddon.core.fixture.Calls
import com.davils.kaddon.core.fixture.GreetingBuilder
import com.davils.kaddon.core.fixture.RecordingOrigin
import com.davils.kaddon.core.fixture.Trail
import com.davils.kaddon.core.fixture.plugin
import com.davils.kaddon.core.fixture.testHost
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.pipeline.PipelineResult
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Duration.Companion.milliseconds

private const val GREETER: String = "test.greeter"
private const val FIRST: String = "first"
private const val SECOND: String = "second"
private const val SETUP: String = "setup"
private const val START: String = "start"
private const val REQUEST: String = "request"
private const val PLUGIN: String = "test.plugin"
private const val ABSENT: String = "test.absent"

private val Greeter = createAddon(id = GREETER, configuration = ::GreetingBuilder) {
    start { configuration.text }
}

private val BrokenGreeter = createAddon<String>(id = GREETER) {
    start { error("broken start") }
}

private fun fragile(broken: MutableStateFlow<String>) = createAddon(id = GREETER, configuration = ::GreetingBuilder) {
    check(broken.value != SETUP) { "broken setup" }
    start {
        check(broken.value != START) { "broken start" }
        configuration.text
    }
}

private fun slow(entered: CompletableDeferred<Unit>, gate: CompletableDeferred<Unit>) =
    createAddon<String>(id = GREETER) {
        intercept(Calls, CallPhase) { _ ->
            entered.complete(Unit)
            gate.await()
        }
        start { GREETER }
    }

class HostReloadTest : FunSpec({
    context("a reload") {
        test("replaces the addon and releases the origin of the old one once the new one runs") {
            withScope { scope ->
                val old = RecordingOrigin()
                val new = RecordingOrigin()
                val host = testHost(scope) { install(Greeter, old) { text = FIRST } }
                host.start()
                val handle = host.reload(Greeter, new) { text = SECOND }.getOrNull()
                handle?.origin shouldBe new
                host.addons.find(Greeter) shouldBe SECOND
                old.released.value shouldBe 1
                new.released.value shouldBe 0
                host.stop()
                new.released.value shouldBe 1
            }
        }

        test("loads the old addon again when the new one does not start") {
            withScope { scope ->
                val old = RecordingOrigin()
                val new = RecordingOrigin()
                val host = testHost(scope) { install(Greeter, old) { text = FIRST } }
                host.start()
                val failure = host.reload(BrokenGreeter, new).failureOrNull()
                failure shouldBe LoadFailure.StartFailed(
                    addon = AddonId(GREETER),
                    failure = StartFailure.AddonFailed(AddonId(GREETER), IllegalStateException::class),
                )
                host.addons.find(Greeter) shouldBe FIRST
                new.released.value shouldBe 1
                old.released.value shouldBe 0
                old.entered.value shouldBe 2
                host.stop()
                old.released.value shouldBe 1
            }
        }

        test("releases the old origin when the old addon does not start again either") {
            withScope { scope ->
                listOf(SETUP, START).forEach { phase ->
                    val broken = MutableStateFlow("")
                    val old = RecordingOrigin()
                    val host = testHost(scope) { install(fragile(broken), old) { text = FIRST } }
                    host.start()
                    broken.value = phase
                    val failure = host.reload(BrokenGreeter).failureOrNull()
                    (failure is LoadFailure.StartFailed) shouldBe true
                    host.addons.installed shouldBe emptyList()
                    old.released.value shouldBe 1
                    host.stop()
                }
            }
        }

        test("is refused when the old addon cannot be unloaded") {
            withScope { scope ->
                val entered = CompletableDeferred<Unit>()
                val gate = CompletableDeferred<Unit>()
                val origin = RecordingOrigin()
                val host = testHost(scope) {
                    timeouts { drain = 50.milliseconds }
                    install(Base)
                    install(plugin(PLUGIN, Base))
                    install(slow(entered, gate))
                }
                host.start()
                val board = checkNotNull(host.addons.find(Base))
                val running = scope.async { board.calls.execute(REQUEST, Trail()) }
                entered.await()
                host.reload(Greeter, origin).failureOrNull() shouldBe
                    LoadFailure.UnloadFailed(UnloadFailure.Busy(AddonId(GREETER)))
                origin.released.value shouldBe 1
                gate.complete(Unit)
                running.await() shouldBe PipelineResult.Completed(REQUEST)
                host.reload(plugin(ABSENT)).failureOrNull() shouldBe
                    LoadFailure.UnloadFailed(UnloadFailure.NotLoaded(AddonId(ABSENT)))
                host.reload(Base).failureOrNull() shouldBe LoadFailure.UnloadFailed(
                    UnloadFailure.HasDependents(addon = AddonId(BASE), dependents = listOf(AddonId(PLUGIN))),
                )
                host.stop()
            }
        }
    }
})
