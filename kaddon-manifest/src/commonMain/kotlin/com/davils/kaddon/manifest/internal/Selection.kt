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

package com.davils.kaddon.manifest.internal

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.ManifestDependency
import com.davils.kaddon.manifest.resolution.InstalledAddon
import com.davils.kaddon.manifest.resolution.ResolutionProblem
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.version.SemanticVersion

internal class Selection(
    candidates: List<AddonManifest>,
    installed: List<InstalledAddon>,
    private val host: SemanticVersion?,
    private val api: SemanticVersion,
) {
    private val installedVersions: Map<AddonId, SemanticVersion> =
        installed.associate { addon -> addon.id to addon.version }
    private val ordered: List<AddonManifest> = candidates.sortedWith(CANDIDATE_ORDER)
    private val offered: Set<AddonId> = ordered.map { manifest -> manifest.id }.toSet()
    private val ids: List<AddonId> = offered.sorted()
    private val remaining: Map<AddonId, MutableList<AddonManifest>> = ids.associateWith { mutableListOf() }
    private val duplicates: MutableList<Refused> = mutableListOf()
    private val refused: MutableList<Refused> = mutableListOf()

    val order: List<AddonManifest>

    val problems: List<ResolutionProblem>

    init {
        admit()
        do {
            val isChanged = step()
        } while (isChanged)
        val selection = selectionOf()
        order = orderOf(selection).immutableList()
        val unselected = refused.filter { found -> found.manifest.id !in selection }
        val reported = (duplicates + unselected).sortedWith(REFUSAL_ORDER)
        problems = reported.map { found -> found.problem }.immutableList()
    }

    private fun admit() {
        val byId = ordered.groupBy { manifest -> manifest.id }
        byId.forEach { (id, versions) ->
            val byPrecedence = versions.groupBy { manifest -> manifest.version.withoutBuild() }
            byPrecedence.values.forEach { same -> admitVersion(id, same) }
        }
    }

    private fun admitVersion(id: AddonId, same: List<AddonManifest>) {
        val first = same.first()
        val isDuplicate = same.size > 1 || id in installedVersions
        if (isDuplicate) {
            duplicates += Refused(first, ResolutionProblem.Duplicate(id = id, version = first.version))
            return
        }
        val problem = incompatibilityOf(first)
        if (problem != null) {
            refused += Refused(first, problem)
            return
        }
        remaining.getValue(id).add(first)
    }

    private fun incompatibilityOf(manifest: AddonManifest): ResolutionProblem? {
        val isApiCompatible = manifest.api.contains(api)
        if (isApiCompatible) return hostIncompatibilityOf(manifest)
        return ResolutionProblem.ApiIncompatible(
            id = manifest.id,
            version = manifest.version,
            range = manifest.api,
            api = api,
        )
    }

    private fun hostIncompatibilityOf(manifest: AddonManifest): ResolutionProblem? {
        val range = manifest.host ?: return null
        val isHostCompatible = host != null && range.contains(host)
        val problem = ResolutionProblem.HostIncompatible(
            id = manifest.id,
            version = manifest.version,
            range = range,
            host = host,
        )
        return problem.takeIf { !isHostCompatible }
    }

    private fun step(): Boolean {
        val selection = selectionOf()
        return removeBroken(selection) || removeCycles(selection) || settle(selection)
    }

    private fun selectionOf(): Map<AddonId, AddonManifest> {
        val selection = linkedMapOf<AddonId, AddonManifest>()
        ids.forEach { id ->
            val versions = remaining.getValue(id)
            versions.firstOrNull()?.let { highest -> selection[id] = highest }
        }
        return selection
    }

    private fun removeBroken(selection: Map<AddonId, AddonManifest>): Boolean {
        val broken = selection.values.mapNotNull { manifest ->
            val problem = manifest.dependencies.firstNotNullOfOrNull { dependency ->
                brokenBy(manifest, dependency, selection)
            }
            problem?.let { found -> Refused(manifest, found) }
        }
        broken.forEach(::remove)
        return broken.isNotEmpty()
    }

    private fun brokenBy(
        manifest: AddonManifest,
        dependency: ManifestDependency,
        selection: Map<AddonId, AddonManifest>,
    ): ResolutionProblem? {
        val installedVersion = installedVersions[dependency.id]
        if (installedVersion != null) return incompatibleOrNull(manifest, dependency, installedVersion)
        return absenceOf(manifest, dependency, selection)
    }

    private fun incompatibleOrNull(
        manifest: AddonManifest,
        dependency: ManifestDependency,
        version: SemanticVersion,
    ): ResolutionProblem? = incompatible(manifest, dependency).takeIf { !dependency.range.contains(version) }

    private fun absenceOf(
        manifest: AddonManifest,
        dependency: ManifestDependency,
        selection: Map<AddonId, AddonManifest>,
    ): ResolutionProblem? {
        val isSatisfiable = dependency.id in selection || dependency.isOptional
        if (isSatisfiable) return null
        val failed = ResolutionProblem.DependencyFailed(manifest.id, manifest.version, dependency.id)
        val missing = ResolutionProblem.Missing(
            id = manifest.id,
            version = manifest.version,
            dependency = dependency.id,
            range = dependency.range,
        )
        return failed.takeIf { dependency.id in offered } ?: missing
    }

    private fun removeCycles(selection: Map<AddonId, AddonManifest>): Boolean {
        val core = cyclicOf(selection)
        val cycle = core.sorted().immutableList()
        val fallback = cycle.firstOrNull { id -> remaining.getValue(id).size > 1 }
        val broken = fallback?.let(::listOf) ?: cycle
        broken.forEach { id ->
            val manifest = selection.getValue(id)
            val problem = ResolutionProblem.Cycle(id = manifest.id, version = manifest.version, cycle = cycle)
            remove(Refused(manifest, problem))
        }
        return core.isNotEmpty()
    }

    private fun settle(selection: Map<AddonId, AddonManifest>): Boolean {
        val requirements = requirementsOf(selection)
        val conflicted = selection.keys.firstOrNull { id ->
            val chosen = selection.getValue(id)
            requirements[id].orEmpty().any { (_, dependency) -> !dependency.range.contains(chosen.version) }
        }
        conflicted?.let { id -> resolveConflict(id, selection.getValue(id), requirements.getValue(id)) }
        return conflicted != null
    }

    private fun resolveConflict(id: AddonId, chosen: AddonManifest, requirements: List<Requirement>) {
        val versions = remaining.getValue(id)
        val best = versions.firstOrNull { manifest ->
            requirements.all { (_, need) -> need.range.contains(manifest.version) }
        }
        if (best != null) {
            versions.subList(fromIndex = 0, toIndex = versions.indexOf(best)).clear()
            return
        }
        val unmet = requirements.filter { (_, need) -> !need.range.contains(chosen.version) }
        unmet.forEach { (dependent, need) -> remove(Refused(dependent, incompatible(dependent, need))) }
    }

    private fun remove(refusal: Refused) {
        val manifest = refusal.manifest
        remaining.getValue(manifest.id).remove(manifest)
        refused += refusal
    }

    private fun orderOf(selection: Map<AddonId, AddonManifest>): List<AddonManifest> {
        val needs = selection.mapValues { (_, manifest) -> neededOf(manifest, selection) }
        val placed = linkedSetOf<AddonId>()
        var ready = needs.keys.filter { id -> needs.getValue(id).isEmpty() }
        while (ready.isNotEmpty()) {
            val next = ready.min()
            placed += next
            ready = needs.keys.filter { id -> id !in placed && placed.containsAll(needs.getValue(id)) }
        }
        return placed.map(selection::getValue)
    }

    private companion object {
        private val NEWEST_FIRST: Comparator<AddonManifest> = Comparator { left, right ->
            SemanticVersion.TOTAL_ORDER.compare(right.version, left.version)
        }

        private val CANDIDATE_ORDER: Comparator<AddonManifest> =
            compareBy<AddonManifest> { manifest -> manifest.id }.then(NEWEST_FIRST)

        private val REFUSAL_ORDER: Comparator<Refused> = Comparator { left, right ->
            CANDIDATE_ORDER.compare(left.manifest, right.manifest)
        }

        private fun incompatible(manifest: AddonManifest, dependency: ManifestDependency): ResolutionProblem =
            ResolutionProblem.Incompatible(
                id = manifest.id,
                version = manifest.version,
                dependency = dependency.id,
                range = dependency.range,
            )

        private fun neededOf(manifest: AddonManifest, selection: Map<AddonId, AddonManifest>): Set<AddonId> {
            val required = manifest.dependencies.filterNot { dependency -> dependency.isOptional }
            val needed = required.map { dependency -> dependency.id }
            return needed.filter { id -> id in selection }.toSet()
        }

        private fun requirementsOf(selection: Map<AddonId, AddonManifest>): Map<AddonId, List<Requirement>> {
            val requirements = selection.values.flatMap { manifest ->
                manifest.dependencies.map { dependency -> Requirement(manifest, dependency) }
            }
            return requirements.groupBy { requirement -> requirement.dependency.id }
        }

        private fun cyclicOf(selection: Map<AddonId, AddonManifest>): Set<AddonId> {
            val needs = selection.mapValues { (_, manifest) -> neededOf(manifest, selection) }
            val left = needs.keys.toMutableSet()
            peel(left) { id -> needs.getValue(id).none { needed -> needed in left } }
            peel(left) { id -> left.none { other -> id in needs.getValue(other) } }
            return left
        }

        private fun peel(left: MutableSet<AddonId>, isLoose: (AddonId) -> Boolean) {
            var loose = left.filter(isLoose)
            while (loose.isNotEmpty()) {
                left -= loose.toSet()
                loose = left.filter(isLoose)
            }
        }
    }
}
