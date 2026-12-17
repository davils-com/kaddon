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

package com.davils.kaddon.core.internal

import com.davils.kaddon.core.HostLimits
import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.collection.immutableMap
import com.davils.kore.core.validation.violation.ViolationCode

internal class Assembly(
    candidates: List<Member<*, *>>,
    existing: List<Member<*, *>>,
    limits: HostLimits,
    isComplete: Boolean,
) {
    private val reported: MutableMap<AddonId, MutableList<Problem>> = linkedMapOf()

    val order: List<Member<*, *>>

    val problems: Map<AddonId, List<Problem>>

    init {
        val present = existing.map { member -> member.id }.toSet()
        val unique = uniqueOf(candidates, present)
        unique.forEach(::checkSetup)
        val known = present + unique.map { member -> member.id }
        unique.forEach { member -> checkNeeds(member, known) }
        val ids = unique.map { member -> member.id }.toSet()
        val extensions = ExtensionCheck(
            members = existing + unique,
            candidates = ids,
            limit = limits.extensions,
            isComplete = isComplete,
        )
        val pipelines = PipelineCheck(
            members = existing + unique,
            candidates = ids,
            limit = limits.interceptors,
            isComplete = isComplete,
        )
        pipelines.problems().forEach { (id, problem) ->
            report(id = id, message = problem.message, code = problem.code)
        }
        extensions.refusals().forEach { (id, refusal) ->
            report(id = id, message = refusal.message, code = refusal.code)
        }
        order = orderOf(unique, present).immutableList()
        problems = reported.mapValues { (_, found) -> found.immutableList() }.immutableMap()
    }

    private fun report(id: AddonId, message: String, code: ViolationCode) {
        reported.getOrPut(id) { mutableListOf() }.add(Problem(message, code))
    }

    private fun uniqueOf(candidates: List<Member<*, *>>, present: Set<AddonId>): List<Member<*, *>> {
        val byId = candidates.groupBy { member -> member.id }
        byId.filter { (id, found) -> found.size > 1 || id in present }.keys.forEach { id ->
            report(id = id, message = DUPLICATE_MESSAGE, code = ViolationCodes.DUPLICATE_ADDON)
        }
        return byId.values.map { found -> found.first() }
    }

    private fun checkSetup(member: Member<*, *>) {
        val failure = member.failure
        if (failure != null) {
            report(id = member.id, message = "failed in its setup with ${nameOf(failure::class)}", code = SETUP)
            return
        }
        if (member.recording.isOverflowing) {
            val message = "records more than ${Limits.MAX_DECLARATIONS} declarations"
            report(id = member.id, message = message, code = ViolationCodes.TOO_MANY_DECLARATIONS)
        }
        val starts = member.recording.starts.size
        if (starts == 1) return
        report(id = member.id, message = "declares $starts starts, but exactly one is required", code = SETUP)
    }

    private fun checkNeeds(member: Member<*, *>, known: Set<AddonId>) {
        val missing = member.recording.needs.filter { need -> need.id !in known }
        missing.forEach { need ->
            val message = "requires ${need.id}, which is not installed"
            report(id = member.id, message = message, code = ViolationCodes.MISSING_ADDON)
        }
    }

    private fun orderOf(members: List<Member<*, *>>, present: Set<AddonId>): List<Member<*, *>> {
        val ordered = linkedSetOf<Member<*, *>>()
        val candidates = members.map { member -> member.id }.toSet()
        val placed = present.toMutableSet()
        val needed = members.flatMap { member -> member.recording.needs }
        placed += needed.map { need -> need.id }.filter { id -> id !in candidates }
        var ready = readyOf(members, ordered, placed)
        while (ready.isNotEmpty()) {
            ordered += ready
            placed += ready.map { member -> member.id }
            ready = readyOf(members, ordered, placed)
        }
        val cyclic = members.filter { member -> member !in ordered }
        val ids = cyclic.joinToString { member -> member.id.value }
        cyclic.forEach { member ->
            report(id = member.id, message = "requires addons in a cycle among $ids", code = ViolationCodes.ADDON_CYCLE)
        }
        return ordered.toList()
    }

    private fun readyOf(
        members: List<Member<*, *>>,
        ordered: Set<Member<*, *>>,
        placed: Set<AddonId>,
    ): List<Member<*, *>> = members.filter { member ->
        member !in ordered && member.recording.needs.all { need -> need.id in placed }
    }

    private companion object {
        private const val DUPLICATE_MESSAGE: String = "is installed more than once or has the id of another addon"
        private val SETUP: ViolationCode = ViolationCodes.INVALID_SETUP
    }
}
