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
import com.davils.kaddon.core.fixture.HOST_NAME
import com.davils.kaddon.core.fixture.RecordingTracer
import com.davils.kaddon.core.fixture.Trail
import com.davils.kaddon.core.fixture.plugin
import com.davils.kaddon.core.fixture.testHost
import com.davils.kaddon.core.fixture.valuesOf
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.core.pipeline.PipelineResult
import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.core.service.Services
import com.davils.kaddon.core.service.hostService
import com.davils.kollect.core.meterRegistry
import com.davils.kollect.core.trace.SpanOutcome
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

private const val PLUGIN: String = "test.plugin"
private const val FAILING: String = "test.failing"
private const val SEEKER: String = "test.seeker"
private const val STORAGE: String = "storage"
private const val REQUEST: String = "request"
private const val CALLS: String = "test.calls"
private const val EXECUTIONS: String = "kaddon.pipeline.execution.duration"
private const val EXECUTE_SPAN: String = "kaddon.pipeline.execute"
private const val FAILED: String = "failed"
private const val ADDONS: String = "kaddon.host.addons"
private const val ONCE: Double = 1.0
private const val TWICE: Double = 2.0
private const val THRICE: Double = 3.0
private const val FOUR_TIMES: Double = 4.0

private val Read = Capability("storage.read")
private val Storage = hostService<String>(name = STORAGE, capability = Read)

private val Failing = createAddon<String>(id = FAILING) {
    intercept(Calls, CallPhase) { _ -> error("broken interceptor") }
    start { FAILING }
}

private val Seeker = createAddon<Services>(id = SEEKER) {
    uses(Read)
    start { services }
}

private val BrokenStart = createAddon<String>(id = "test.broken") {
    start { error("broken start") }
}

private fun hanging(entered: CompletableDeferred<Unit>) = createAddon<String>(id = "test.hanging") {
    intercept(Calls, CallPhase) { _ ->
        entered.complete(Unit)
        awaitCancellation()
    }
    start { "hanging" }
}

class HostTelemetryTest : FunSpec({
    context("the meters and spans of a host") {
        test("count the addons, their starts and stops, the executions, the changes and the denials") {
            withScope { scope ->
                val registry = meterRegistry()
                val tracer = RecordingTracer()
                val host = testHost(scope) {
                    telemetry {
                        meters = registry
                        this.tracer = tracer
                    }
                    service(Storage, "stored")
                    install(Base)
                    install(plugin(PLUGIN, Base))
                    install(Seeker)
                }
                host.start()
                registry.valuesOf(ADDONS)[listOf(HOST_NAME, "running")] shouldBe THRICE
                registry.valuesOf("kaddon.extension.extensions") shouldBe
                    mapOf(listOf(HOST_NAME, "test.greetings") to ONCE)
                checkNotNull(host.addons.find(Seeker)).find(Storage) shouldBe null
                registry.valuesOf("kaddon.service.denials") shouldBe mapOf(listOf(HOST_NAME, STORAGE) to ONCE)
                val board = checkNotNull(host.addons.find(Base))
                board.calls.execute(REQUEST, Trail()) shouldBe PipelineResult.Completed(REQUEST)
                host.load(Failing).getOrNull()?.id shouldBe AddonId(FAILING)
                host.load(BrokenStart).getOrNull() shouldBe null
                host.load(Failing).getOrNull() shouldBe null
                val failed = board.calls.execute(REQUEST, Trail())
                (failed is PipelineResult.Failed) shouldBe true
                registry.valuesOf(EXECUTIONS) shouldBe mapOf(
                    listOf(HOST_NAME, CALLS, "ok") to ONCE,
                    listOf(HOST_NAME, CALLS, FAILED) to ONCE,
                )
                registry.valuesOf("kaddon.pipeline.interceptor.failures") shouldBe
                    mapOf(listOf(HOST_NAME, CALLS) to ONCE)
                host.unload(AddonId(FAILING)).getOrNull()?.addons shouldBe listOf(AddonId(FAILING))
                host.unload(AddonId(FAILING)).getOrNull() shouldBe null
                registry.valuesOf("kaddon.host.loads") shouldBe mapOf(
                    listOf(HOST_NAME, "loaded") to ONCE,
                    listOf(HOST_NAME, "refused") to TWICE,
                )
                registry.valuesOf("kaddon.host.unloads") shouldBe mapOf(
                    listOf(HOST_NAME, "unloaded") to ONCE,
                    listOf(HOST_NAME, "refused") to ONCE,
                )
                val starts = registry.valuesOf("kaddon.addon.start.duration")
                starts shouldBe mapOf(listOf(HOST_NAME, "started") to FOUR_TIMES, listOf(HOST_NAME, FAILED) to ONCE)
                host.stop()
                registry.valuesOf("kaddon.addon.stop.duration") shouldBe mapOf(listOf(HOST_NAME, "clean") to FOUR_TIMES)
                registry.valuesOf(ADDONS)[listOf(HOST_NAME, "stopped")] shouldBe THRICE
                val spans = tracer.spans.value
                val started = spans.filter { span -> span.operation == "kaddon.addon.start" }
                started.map { span -> span.attributes.value["kaddon.addon"] } shouldBe
                    listOf(BASE, SEEKER, PLUGIN, FAILING, "test.broken")
                started.map { span -> span.outcome.value } shouldBe
                    listOf(SpanOutcome.Ok, SpanOutcome.Ok, SpanOutcome.Ok, SpanOutcome.Ok, SpanOutcome.Error)
                val executed = spans.filter { span -> span.operation == EXECUTE_SPAN }
                executed.map { span -> span.outcome.value } shouldBe listOf(SpanOutcome.Ok, SpanOutcome.Error)
                executed.map { span -> span.attributes.value["kaddon.pipeline"] } shouldBe listOf(CALLS, CALLS)
            }
        }

        test("end the span of an execution that is cancelled as failed") {
            withScope { scope ->
                val registry = meterRegistry()
                val tracer = RecordingTracer()
                val entered = CompletableDeferred<Unit>()
                val host = testHost(scope) {
                    telemetry {
                        meters = registry
                        this.tracer = tracer
                    }
                    install(Base)
                    install(hanging(entered))
                }
                host.start()
                val board = checkNotNull(host.addons.find(Base))
                val running = scope.launch { val _ = board.calls.execute(REQUEST, Trail()) }
                entered.await()
                running.cancelAndJoin()
                val executed = tracer.spans.value.filter { span -> span.operation == EXECUTE_SPAN }
                executed.map { span -> span.outcome.value } shouldBe listOf(SpanOutcome.Error)
                registry.valuesOf(EXECUTIONS) shouldBe
                    mapOf(listOf(HOST_NAME, CALLS, FAILED) to ONCE)
                host.stop()
            }
        }
    }
})
