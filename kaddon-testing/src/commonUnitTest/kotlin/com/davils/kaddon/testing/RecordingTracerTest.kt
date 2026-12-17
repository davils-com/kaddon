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

package com.davils.kaddon.testing

import com.davils.kollect.core.trace.SpanKind
import com.davils.kollect.core.trace.SpanOutcome
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val OPERATION: String = "kaddon.addon.start"
private const val KEY: String = "kaddon.addon"
private const val CURRENCY: String = "currency"
private const val EXECUTE: String = "kaddon.pipeline.execute"
private const val BILLING: String = "com.acme.billing"

class RecordingTracerTest : FunSpec({
    context("a recording tracer") {
        test("keeps every span it starts with its kind, attributes and outcome") {
            val tracer = RecordingTracer()
            val first = tracer.start(OPERATION)
            val second = tracer.start(EXECUTE, SpanKind.Server)
            first.attribute(key = KEY, value = "com.acme.ledger")
            first.attribute(key = KEY, value = BILLING)
            first.end(SpanOutcome.Error)
            val spans = tracer.spans
            spans.map { span -> span.operation } shouldBe listOf(OPERATION, EXECUTE)
            spans.map { span -> span.kind } shouldBe listOf(SpanKind.Internal, SpanKind.Server)
            spans.first().attributes shouldBe mapOf(KEY to BILLING)
            spans.first().outcome shouldBe SpanOutcome.Error
            spans.last().outcome shouldBe null
            second.end(SpanOutcome.Ok)
            spans.last().outcome shouldBe SpanOutcome.Ok
        }

        test("hands out spans that do not change afterwards and shows counts") {
            val tracer = RecordingTracer()
            val span = tracer.start(OPERATION)
            val taken = tracer.spans
            val _ = tracer.start(OPERATION)
            taken.size shouldBe 1
            tracer.toString() shouldBe "RecordingTracer(spans=2)"
            span.attribute(key = KEY, value = BILLING)
            span.toString() shouldBe "RecordedSpan(operation=$OPERATION, attributes=1, outcome=running)"
            span.end(SpanOutcome.Ok)
            span.toString() shouldBe "RecordedSpan(operation=$OPERATION, attributes=1, outcome=ok)"
        }
    }

    context("map settings") {
        test("hold their values by key and never show a value") {
            val settings = MapSettings(mapOf(CURRENCY to "EUR"))
            settings.keys shouldBe setOf(CURRENCY)
            settings.value(CURRENCY) shouldBe "EUR"
            settings.value("missing") shouldBe null
            settings.toString() shouldBe "MapSettings(keys=1)"
        }
    }
})
