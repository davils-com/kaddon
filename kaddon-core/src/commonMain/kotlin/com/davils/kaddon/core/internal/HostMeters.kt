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
package com.davils.kaddon.core.internal

import com.davils.kaddon.core.addon.AddonState
import com.davils.kollect.core.Family
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.declare.FamilyBuilder
import com.davils.kollect.core.meter.Counter
import com.davils.kollect.core.meter.Gauge
import com.davils.kollect.core.meter.Timer
import kotlin.time.Duration

private const val HOST: String = "host"
private const val STATE: String = "state"
private const val OUTCOME: String = "outcome"
private const val PIPELINE: String = "pipeline"
private const val POINT: String = "point"
private const val SERVICE: String = "service"

internal class HostMeters(registry: MeterRegistry, private val host: String) {
    private val addons: Family<Gauge> = gaugeOf(
        registry = registry,
        metric = "kaddon.host.addons",
        text = "The addons of a host by their state.",
        labels = { labelKeys(HOST, STATE) },
    )
    private val starts: Family<Timer> = timerOf(
        registry = registry,
        metric = "kaddon.addon.start.duration",
        text = "How long the starts of addons took, by whether they started.",
        labels = { labelKeys(HOST, OUTCOME) },
    )
    private val stops: Family<Timer> = timerOf(
        registry = registry,
        metric = "kaddon.addon.stop.duration",
        text = "How long the stops of addons took, by whether they stopped cleanly.",
        labels = { labelKeys(HOST, OUTCOME) },
    )
    private val executions: Family<Timer> = timerOf(
        registry = registry,
        metric = "kaddon.pipeline.execution.duration",
        text = "How long the executions of pipelines took, by how they ended.",
        labels = { labelKeys(HOST, PIPELINE, OUTCOME) },
    )
    private val interceptorFailures: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.pipeline.interceptor.failures",
        text = "The interceptors of pipelines that failed.",
        labels = { labelKeys(HOST, PIPELINE) },
    )
    private val extensions: Family<Gauge> = gaugeOf(
        registry = registry,
        metric = "kaddon.extension.extensions",
        text = "The extensions of the extension points of a host.",
        labels = { labelKeys(HOST, POINT) },
    )
    private val loads: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.host.loads",
        text = "The loads of addons into a running host, by whether they loaded.",
        labels = { labelKeys(HOST, OUTCOME) },
    )
    private val unloads: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.host.unloads",
        text = "The unloads of addons from a running host, by whether they unloaded.",
        labels = { labelKeys(HOST, OUTCOME) },
    )
    private val denials: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.service.denials",
        text = "The services of a host denied to addons.",
        labels = { labelKeys(HOST, SERVICE) },
    )

    fun states(counts: Map<AddonState, Int>) {
        AddonState.entries.forEach { state ->
            val gauge = addons.with(host, labelOf(state))
            gauge.set(counts.getOrElse(state) { 0 }.toDouble())
        }
    }

    fun started(isStarted: Boolean, elapsed: Duration) {
        val timer = starts.with(host, STARTED.takeIf { isStarted } ?: FAILED)
        timer.record(elapsed)
    }

    fun stopped(isClean: Boolean, elapsed: Duration) {
        val timer = stops.with(host, CLEAN.takeIf { isClean } ?: UNCLEAN)
        timer.record(elapsed)
    }

    fun executed(pipeline: String, outcome: String, elapsed: Duration) {
        val timer = executions.with(host, pipeline, outcome)
        timer.record(elapsed)
    }

    fun interceptorFailed(pipeline: String) {
        val counter = interceptorFailures.with(host, pipeline)
        counter.increment()
    }

    fun extensions(point: String, count: Int) {
        val gauge = extensions.with(host, point)
        gauge.set(count.toDouble())
    }

    fun loaded(isLoaded: Boolean) {
        val counter = loads.with(host, LOADED.takeIf { isLoaded } ?: REFUSED)
        counter.increment()
    }

    fun unloaded(isUnloaded: Boolean) {
        val counter = unloads.with(host, UNLOADED.takeIf { isUnloaded } ?: REFUSED)
        counter.increment()
    }

    fun denied(service: String) {
        val counter = denials.with(host, service)
        counter.increment()
    }

    private companion object {
        private const val STARTED: String = "started"
        private const val FAILED: String = "failed"
        private const val CLEAN: String = "clean"
        private const val UNCLEAN: String = "unclean"
        private const val LOADED: String = "loaded"
        private const val UNLOADED: String = "unloaded"
        private const val REFUSED: String = "refused"

        private fun labelOf(state: AddonState): String = state.name.lowercase()

        private fun gaugeOf(
            registry: MeterRegistry,
            metric: String,
            text: String,
            labels: FamilyBuilder.() -> Unit,
        ): Family<Gauge> {
            val registration = registry.gauge(metric) {
                description = text
                labels()
            }
            return registration.family
        }

        private fun timerOf(
            registry: MeterRegistry,
            metric: String,
            text: String,
            labels: FamilyBuilder.() -> Unit,
        ): Family<Timer> {
            val registration = registry.timer(metric) {
                description = text
                labels()
            }
            return registration.family
        }

        private fun counterOf(
            registry: MeterRegistry,
            metric: String,
            text: String,
            labels: FamilyBuilder.() -> Unit,
        ): Family<Counter> {
            val registration = registry.counter(metric) {
                description = text
                labels()
            }
            return registration.family
        }
    }
}
