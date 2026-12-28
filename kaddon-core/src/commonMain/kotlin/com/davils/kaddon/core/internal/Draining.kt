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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.failure.attempted
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.reflect.KClass

internal class Draining(private val environment: Environment) {
    suspend fun drain(targets: List<Member<*, *>>): List<AddonId>? {
        val asked = mutableListOf<Departure>()
        val closed = mutableListOf<Member<*, *>>()
        var isDrained = false
        try {
            val undrained = depart(targets = targets, asked = asked)
            closed += targets.filter { member -> member.leases.close() }
            isDrained = isIdle(targets)
            return undrained.takeIf { isDrained }
        } finally {
            if (!isDrained) withContext(NonCancellable) { reopen(asked = asked, closed = closed) }
        }
    }

    suspend fun depart(targets: List<Member<*, *>>, asked: MutableList<Departure> = mutableListOf()): List<AddonId> {
        val leaving = targets.filter { member -> member.active != null }
        val owners = environment.topology.members.asReversed()
        val departures = owners.flatMap { owner -> owner.departures(leaving) }
        val undrained = departures.filterNot { departure ->
            asked += departure
            isDrained(departure)
        }
        return undrained.map { departure -> departure.owner.id }.distinct()
    }

    private suspend fun isDrained(departure: Departure): Boolean =
        isHandled(departure = departure, block = departure.drain) { cause ->
            environment.log.drainFailed(id = departure.owner.id, point = departure.point, cause = cause)
        }

    private suspend fun isIdle(targets: List<Member<*, *>>): Boolean {
        val idle = withTimeoutOrNull(environment.timeouts.drain) {
            targets.forEach { member -> member.leases.drained() }
        }
        return idle != null
    }

    private suspend fun reopen(asked: List<Departure>, closed: List<Member<*, *>>) {
        closed.forEach { member -> member.leases.open() }
        asked.asReversed().forEach { departure -> resume(departure) }
    }

    private suspend fun resume(departure: Departure) {
        val _ = isHandled(departure = departure, block = departure.resume) { cause ->
            environment.log.resumeFailed(id = departure.owner.id, point = departure.point, cause = cause)
        }
    }

    private suspend fun isHandled(
        departure: Departure,
        block: suspend () -> Unit,
        report: (KClass<out Throwable>?) -> Unit,
    ): Boolean {
        val outcome = withTimeoutOrNull(environment.timeouts.drain) {
            withContext(environment.dispatcher + departure.owner.originContext) { attempted { block() } }
        }
        val isHandled = outcome?.isSuccess == true
        val cause = outcome?.exceptionOrNull()
        if (!isHandled) report(cause?.let { found -> found::class })
        return isHandled
    }
}
