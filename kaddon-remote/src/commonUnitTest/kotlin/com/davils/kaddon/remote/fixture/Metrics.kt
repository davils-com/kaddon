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

package com.davils.kaddon.remote.fixture

import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.name.MetricName
import com.davils.kollect.core.snapshot.GaugePoint
import com.davils.kollect.core.snapshot.HistogramPoint
import com.davils.kollect.core.snapshot.InfoPoint
import com.davils.kollect.core.snapshot.Point
import com.davils.kollect.core.snapshot.StateSetPoint
import com.davils.kollect.core.snapshot.SumPoint

internal fun MeterRegistry.valuesOf(name: String): Map<List<String>, Double> {
    val snapshot = snapshot()
    val family = snapshot.family(MetricName.of(name)) ?: return emptyMap()
    return family.points.associate { point -> point.labels.values to valueOf(point) }
}

private fun valueOf(point: Point): Double = when (point) {
    is GaugePoint -> point.value
    is SumPoint -> point.value
    is HistogramPoint -> point.count.toDouble()
    is InfoPoint -> 1.0
    is StateSetPoint -> 1.0
}
