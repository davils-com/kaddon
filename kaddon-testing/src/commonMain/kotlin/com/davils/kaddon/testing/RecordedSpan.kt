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
import com.davils.kollect.core.trace.SpanOutcome
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableMap
import com.davils.kore.core.concurrency.Guard
import com.davils.kore.core.concurrency.guard

/**
 * A span a [RecordingTracer] started, with the attributes and the outcome it was given so far.
 *
 * The span is thread-safe.
 *
 * @property operation the name of the operation, such as `kaddon.addon.start`.
 * @property kind the kind of the span.
 * @since 1.0.0
 */
public class RecordedSpan internal constructor(public val operation: String, public val kind: SpanKind) : Span {
    private val guard: Guard = guard()
    private val recorded: MutableMap<String, String> = linkedMapOf()
    private var ended: SpanOutcome? = null

    /**
     * The attributes set so far, by key; a copy that does not change afterwards. A key set twice keeps its last
     * value.
     *
     * @since 1.0.0
     */
    public val attributes: Map<String, String> get() = guard.locked { recorded.immutableMap() }

    /**
     * The outcome the span ended with, or `null` while it runs. A span ended twice keeps its last outcome.
     *
     * @since 1.0.0
     */
    public val outcome: SpanOutcome? get() = guard.locked { ended }

    /**
     * Keeps the attribute.
     *
     * @param key the key of the attribute.
     * @param value the value of the attribute.
     * @since 1.0.0
     */
    override fun attribute(key: String, value: String) {
        guard.locked { recorded[key] = value }
    }

    /**
     * Keeps the outcome.
     *
     * @param outcome the outcome.
     * @since 1.0.0
     */
    override fun end(outcome: SpanOutcome) {
        guard.locked { ended = outcome }
    }

    /**
     * Shows the operation, the number of attributes and the label of the outcome, `running` while the span runs.
     *
     * @return the span as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "RecordedSpan(operation=$operation, attributes=${attributes.size}, outcome=${shownOutcome()})"

    private fun shownOutcome(): String {
        val ended = outcome ?: return RUNNING
        return ended.label
    }

    private companion object {
        const val RUNNING: String = "running"
    }
}
