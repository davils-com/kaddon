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

package com.davils.kaddon.remote.internal

import com.davils.kaddon.remote.Role
import com.davils.kollect.core.Family
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.meter.Counter
import com.davils.kore.core.failure.isolated

private const val HOST: String = "host"
private const val ROLE: String = "role"
private const val INBOUND: String = "in"
private const val OUTBOUND: String = "out"

internal class RemoteMeters(registry: MeterRegistry, private val host: String, role: Role) {
    private val role: String = role.name.lowercase()
    private val frames: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.remote.frames",
        text = "The frames a session sent and received.",
        label = "direction",
    )
    private val bytes: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.remote.bytes",
        text = "The bytes a session sent and received, frame headers included.",
        label = "direction",
    )
    private val calls: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.remote.calls",
        text = "The calls, health checks and lifecycle requests a server made, by outcome.",
        label = "outcome",
    )
    private val faults: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.remote.faults",
        text = "The faults a session sent or received, by code.",
        label = "code",
    )
    private val violations: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.remote.violations",
        text = "The breaches of the protocol by the other side, by kind.",
        label = "kind",
    )
    private val dropped: Family<Counter> = counterOf(
        registry = registry,
        metric = "kaddon.remote.dropped",
        text = "The notifications and log records a server dropped, by kind.",
        label = "kind",
    )

    fun received(count: Int) {
        add(bytes, INBOUND, count.toLong())
    }

    fun receivedFrame() {
        add(frames, INBOUND, 1L)
    }

    fun sent(count: Int) {
        add(frames, OUTBOUND, 1L)
        add(bytes, OUTBOUND, count.toLong())
    }

    fun called(outcome: String) {
        add(calls, outcome, 1L)
    }

    fun faulted(code: String) {
        add(faults, code, 1L)
    }

    fun violated(kind: String) {
        add(violations, kind, 1L)
    }

    fun dropped(kind: String) {
        add(dropped, kind, 1L)
    }

    private fun add(family: Family<Counter>, label: String, amount: Long) {
        val _ = isolated { family.with(host, role, label).add(amount) }
    }

    private companion object {
        private fun counterOf(registry: MeterRegistry, metric: String, text: String, label: String): Family<Counter> {
            val registration = registry.counter(metric) {
                description = text
                labelKeys(HOST, ROLE, label)
            }
            return registration.family
        }
    }
}
