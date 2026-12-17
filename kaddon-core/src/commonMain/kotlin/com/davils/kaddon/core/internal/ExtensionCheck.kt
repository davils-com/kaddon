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
import com.davils.kaddon.core.extension.Cardinality
import com.davils.kaddon.core.extension.ExtensionRefusal

internal class ExtensionCheck(
    private val members: List<Member<*, *>>,
    private val candidates: Set<AddonId>,
    private val limit: Int,
    private val isComplete: Boolean,
) {
    private val found: MutableList<Pair<AddonId, ExtensionRefusal>> = mutableListOf()

    fun refusals(): List<Pair<AddonId, ExtensionRefusal>> {
        val declarations = members.flatMap { member -> member.recording.points.map { point -> member.id to point } }
        val byName = declarations.groupBy { (_, declared) -> declared.name }
        byName.values.forEach { owners -> owners.drop(1).forEach { (id, declared) -> duplicate(id, declared.name) } }
        val contributions = members.flatMap { member -> member.recording.contributions }
        val byPoint = contributions.groupBy { contribution -> contribution.name }
        byPoint.forEach { (name, extending) ->
            val owner = byName[name]?.first()
            if (owner == null) unknown(extending)
            if (owner != null) checkPoint(owner.first, owner.second, extending)
        }
        return found.toList()
    }

    private fun duplicate(id: AddonId, name: String) {
        found += id to ExtensionRefusal.DuplicatePoint(name)
    }

    private fun unknown(extending: List<Contribution<*>>) {
        if (!isComplete) return
        extending.forEach { contribution ->
            refuse(contribution.addon, ExtensionRefusal.UnknownPoint(contribution.name))
        }
    }

    private fun checkPoint(owner: AddonId, declared: DeclaredPoint<*>, extending: List<Contribution<*>>) {
        val (fitting, misfits) = extending.partition { contribution -> contribution.isOf(declared.point) }
        misfits.forEach { contribution -> blame(contribution.addon, owner, ExtensionRefusal.WrongType(declared.name)) }
        val keyed = fitting.mapNotNull { contribution -> contribution.key?.let { key -> key to contribution.addon } }
        val byKey = keyed.groupBy(keySelector = { (key, _) -> key }, valueTransform = { (_, addon) -> addon })
        byKey.forEach { (key, addons) ->
            addons.drop(1).forEach { addon -> blame(addon, owner, ExtensionRefusal.DuplicateKey(declared.name, key)) }
        }
        val isSingle = declared.point.cardinality == Cardinality.Single
        val allowed = SINGLE.takeIf { isSingle } ?: limit
        val refusal = ExtensionRefusal.SingleTaken(declared.name).takeIf { isSingle }
            ?: ExtensionRefusal.LimitReached(declared.name, limit)
        fitting.drop(allowed).forEach { contribution -> blame(contribution.addon, owner, refusal) }
    }

    private fun blame(contributor: AddonId, owner: AddonId, refusal: ExtensionRefusal) {
        val culprit = contributor.takeIf { id -> id in candidates } ?: owner
        refuse(culprit, refusal)
    }

    private fun refuse(id: AddonId, refusal: ExtensionRefusal) {
        if (id in candidates) found += id to refusal
    }

    private companion object {
        private const val SINGLE: Int = 1
    }
}
