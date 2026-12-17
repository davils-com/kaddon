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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.testing

import com.davils.kollect.core.trace.Span
import com.davils.kollect.core.trace.SpanKind
import com.davils.kollect.core.trace.Tracer
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.concurrency.Guard
import com.davils.kore.core.concurrency.guard

/**
 * A tracer that keeps every span it starts, for tests that check what a host traces, such as
 * `testHost(scope) { telemetry { tracer = recording } }`.
 *
 * The tracer is thread-safe and never blocks for longer than it takes to append a span.
 *
 * @constructor Creates a tracer without spans.
 * @since 1.0.0
 */
public class RecordingTracer : Tracer {
    private val guard: Guard = guard()
    private val started: MutableList<RecordedSpan> = mutableListOf()

    /**
     * The spans started so far, oldest first; a copy that does not change afterwards, while each span keeps
     * recording its attributes and its outcome.
     *
     * @since 1.0.0
     */
    public val spans: List<RecordedSpan> get() = guard.locked { started.immutableList() }

    /**
     * Starts and keeps a span.
     *
     * @param operation the name of the operation.
     * @param kind the kind of the span.
     * @return the span.
     * @since 1.0.0
     */
    override fun start(operation: String, kind: SpanKind): Span {
        val span = RecordedSpan(operation = operation, kind = kind)
        guard.locked { started += span }
        return span
    }

    /**
     * Shows the number of spans.
     *
     * @return the tracer as text.
     * @since 1.0.0
     */
    override fun toString(): String = "RecordingTracer(spans=${spans.size})"
}
