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

import com.davils.knot.failure.FailureHandler
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.trace.Tracer
import com.davils.konfetti.core.EventBus
import com.davils.kore.core.random.Entropy
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Clock
import kotlin.time.TimeSource

/**
 * The telemetry of a host, as [TelemetryBuilder] describes it.
 *
 * Immutable and thread-safe.
 *
 * @property events the event bus, or null for one of the host.
 * @property meters the meters, or null for a registry of the host.
 * @property tracer the tracer.
 * @property clock the clock, for every wall-clock time.
 * @property timeSource the time source, for every duration.
 * @property entropy the secure randomness.
 * @property failures the failure handler, or null for one of the host.
 * @since 1.0.0
 */
public class Telemetry internal constructor(
    public val events: EventBus?,
    public val meters: MeterRegistry?,
    public val tracer: Tracer,
    public val clock: Clock,
    public val timeSource: TimeSource.WithComparableMarks,
    public val entropy: Entropy,
    public val failures: FailureHandler?,
) : Validatable {
    override fun ValidationScope.validate(): Unit = Unit

    /**
     * Shows whether a bus, a registry and a failure handler were handed in.
     *
     * @return the telemetry as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "Telemetry(events=${events != null}, meters=${meters != null}, failures=${failures != null})"
}
