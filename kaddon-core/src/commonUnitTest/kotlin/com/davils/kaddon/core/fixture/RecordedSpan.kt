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

package com.davils.kaddon.core.fixture

import com.davils.kollect.core.trace.Span
import com.davils.kollect.core.trace.SpanOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class RecordedSpan(val operation: String) : Span {
    val attributes: MutableStateFlow<Map<String, String>> = MutableStateFlow(emptyMap())
    val outcome: MutableStateFlow<SpanOutcome?> = MutableStateFlow(null)

    override fun attribute(key: String, value: String) {
        attributes.update { found -> found + (key to value) }
    }

    override fun end(outcome: SpanOutcome) {
        this.outcome.value = outcome
    }
}
