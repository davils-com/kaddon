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

import com.davils.kaddon.core.LoadFailure
import com.davils.kaddon.core.UnloadFailure
import com.davils.kaddon.core.UnloadPolicy
import com.davils.kaddon.core.UnloadReport
import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonEvent
import com.davils.kaddon.core.addon.AddonHandle
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonOrigin
import com.davils.kaddon.core.addon.AddonState
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.fold
import com.davils.kore.core.outcome.map
import com.davils.kore.core.outcome.mapFailure
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.report.ValidationReport
import com.davils.kore.core.validation.validate
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class Changes(private val environment: Environment, private val lifecycle: Lifecycle) {
    private val topology: Topology get() = environment.topology

    suspend fun <B : ValidatingBuilder<C>, C : Validatable, I : Any> load(
        addon: Addon<B, C, I>,
        origin: AddonOrigin,
        configure: B.() -> Unit,
    ): Outcome<AddonHandle, LoadFailure> {
        val installed = installationOf(addon = addon, origin = origin, configure = configure)
        return installed.fold(
            onSuccess = { installation -> install(installation) },
            onFailure = { failure -> refuse(id = addon.id, origin = origin, failure = failure) },
        )
    }

    suspend fun unload(id: AddonId, policy: UnloadPolicy): Outcome<UnloadReport, UnloadFailure> {
        val unloaded = selected(id = id, policy = policy).flatMap { targets -> unloaded(id = id, targets = targets) }
        val failure = unloaded.failureOrNull()
        environment.hostMeters.unloaded(isUnloaded = failure == null)
        if (failure != null) environment.log.unloadFailed(id = id, failure = failure)
        return unloaded
    }

    suspend fun <B : ValidatingBuilder<C>, C : Validatable, I : Any> reload(
        addon: Addon<B, C, I>,
        origin: AddonOrigin,
        configure: B.() -> Unit,
    ): Outcome<AddonHandle, LoadFailure> {
        val selected = selected(id = addon.id, policy = UnloadPolicy.Refuse)
        return selected.fold(
            onSuccess = { targets ->
                replace(targets = targets, addon = addon, origin = origin, configure = configure)
            },
            onFailure = { failure ->
                refuse(id = addon.id, origin = origin, failure = LoadFailure.UnloadFailed(failure))
            },
        )
    }

    suspend fun <T> refuse(id: AddonId, origin: AddonOrigin, failure: LoadFailure): Outcome<T, LoadFailure> {
        lifecycle.release(id = id, origin = origin, context = confinedOf(contextOf(origin)))
        environment.hostMeters.loaded(isLoaded = false)
        environment.log.loadFailed(id = id, failure = failure)
        return Outcome.Failure(failure)
    }

    fun <T> refuse(id: AddonId, failure: UnloadFailure): Outcome<T, UnloadFailure> {
        environment.hostMeters.unloaded(isUnloaded = false)
        environment.log.unloadFailed(id = id, failure = failure)
        return Outcome.Failure(failure)
    }

    private fun <B : ValidatingBuilder<C>, C : Validatable, I : Any> installationOf(
        addon: Addon<B, C, I>,
        origin: AddonOrigin,
        configure: B.() -> Unit,
    ): Outcome<Installation<C, I>, LoadFailure> {
        val configured = isolated { configurationOf(addon = addon, configure = configure) }
        val outcome = configured.getOrNull() ?: return Outcome.Failure(LoadFailure.SetupFailed(addon.id))
        val installed = outcome.map { configuration ->
            Installation(addon = addon, configuration = configuration, origin = origin)
        }
        return installed.mapFailure { report -> LoadFailure.Invalid(addon = addon.id, report = report) }
    }

    private suspend fun install(installation: Installation<*, *>): Outcome<AddonHandle, LoadFailure> {
        val member = installation.record(environment.identity)
        val failure = refusalOf(member) ?: launch(member)
        environment.hostMeters.loaded(isLoaded = failure == null)
        if (failure == null) return Outcome.Success(member.handle)
        lifecycle.release(member)
        environment.log.loadFailed(id = member.id, failure = failure)
        return Outcome.Failure(failure)
    }

    private fun refusalOf(member: Member<*, *>): LoadFailure? {
        val setup = LoadFailure.SetupFailed(member.id).takeIf { member.failure != null }
        val duplicate = LoadFailure.Duplicate(member.id).takeIf { topology.member(member.id) != null }
        return setup ?: duplicate ?: missingOf(member) ?: limitOf() ?: invalidOf(member)
    }

    private fun missingOf(member: Member<*, *>): LoadFailure? {
        val missing = member.recording.needs.firstOrNull { need -> !isRunning(need.id) } ?: return null
        return LoadFailure.MissingDependency(addon = member.id, dependency = missing.id)
    }

    private fun isRunning(id: AddonId): Boolean = topology.member(id)?.state == AddonState.Running

    private fun limitOf(): LoadFailure? {
        val limit = environment.limits.addons
        return LoadFailure.LimitReached(limit).takeIf { topology.members.size >= limit }
    }

    private fun invalidOf(member: Member<*, *>): LoadFailure? {
        val assembly = Assembly(
            candidates = listOf(member),
            existing = topology.members,
            limits = environment.limits,
            isComplete = false,
        )
        val problems = assembly.problems[member.id] ?: return null
        return LoadFailure.Invalid(addon = member.id, report = Refusal(problems).validate(SUBJECT))
    }

    private suspend fun launch(member: Member<*, *>): LoadFailure? {
        environment.observe(member)
        topology.add(member)
        val _ = environment.addonEvents.emit { AddonEvent.Loaded(environment.identity, member.id) }
        environment.log.addonLoaded(member.id)
        environment.refresh(removed = emptyList())
        val failure = lifecycle.start(member) ?: lifecycle.started(member) ?: return null
        val _ = withdraw(listOf(member))
        return LoadFailure.StartFailed(addon = member.id, failure = failure)
    }

    private fun selected(id: AddonId, policy: UnloadPolicy): Outcome<List<Member<*, *>>, UnloadFailure> {
        val member = topology.member(id) ?: return Outcome.Failure(UnloadFailure.NotLoaded(id))
        return targetsOf(member = member, policy = policy)
    }

    private fun targetsOf(member: Member<*, *>, policy: UnloadPolicy): Outcome<List<Member<*, *>>, UnloadFailure> {
        val id = member.id
        val dependents = dependentsOf(member)
        val isRefused = policy == UnloadPolicy.Refuse && dependents.isNotEmpty()
        val ids = dependents.map { dependent -> dependent.id }
        if (isRefused) return Outcome.Failure(UnloadFailure.HasDependents(addon = id, dependents = ids))
        return Outcome.Success((listOf(member) + dependents).asReversed())
    }

    private fun dependentsOf(member: Member<*, *>): List<Member<*, *>> {
        val reached = mutableSetOf(member.id)
        val found = mutableListOf<Member<*, *>>()
        topology.members.forEach { candidate ->
            val isDependent = candidate.recording.needs.any { need -> need.id in reached }
            if (isDependent) {
                reached += candidate.id
                found += candidate
            }
        }
        return found
    }

    private suspend fun unloaded(id: AddonId, targets: List<Member<*, *>>): Outcome<UnloadReport, UnloadFailure> {
        val busy = drain(id = id, targets = targets)
        if (busy != null) return Outcome.Failure(busy)
        val report = withContext(NonCancellable) {
            val withdrawn = withdraw(targets)
            targets.forEach { member -> lifecycle.release(member) }
            withdrawn
        }
        return Outcome.Success(report)
    }

    private suspend fun drain(id: AddonId, targets: List<Member<*, *>>): UnloadFailure? {
        val closed = targets.filter { member -> member.leases.close() }
        var isDrained = false
        try {
            isDrained = isDrained(targets)
            return UnloadFailure.Busy(id).takeUnless { isDrained }
        } finally {
            if (!isDrained) closed.forEach { member -> member.leases.open() }
        }
    }

    private suspend fun isDrained(targets: List<Member<*, *>>): Boolean {
        val drained = withTimeoutOrNull(environment.timeouts.drain) {
            targets.forEach { member -> member.leases.drained() }
        }
        return drained != null
    }

    private suspend fun withdraw(targets: List<Member<*, *>>): UnloadReport {
        val retired = targets.mapNotNull { member -> lifecycle.retire(member = member, isUnload = true) }
        topology.remove(targets)
        environment.refresh(removed = targets)
        targets.forEach { member ->
            member.moveTo(AddonState.Unloaded)
            val _ = environment.addonEvents.emit { AddonEvent.Unloaded(environment.identity, member.id) }
            environment.log.addonUnloaded(member.id)
        }
        val unclean = retired.filterNot { found -> found.isClean }
        return UnloadReport(
            addons = targets.map { member -> member.id },
            unclean = unclean.map { found -> found.id },
            retained = retired.sumOf { found -> found.retained },
        )
    }

    private suspend fun <B : ValidatingBuilder<C>, C : Validatable, I : Any> replace(
        targets: List<Member<*, *>>,
        addon: Addon<B, C, I>,
        origin: AddonOrigin,
        configure: B.() -> Unit,
    ): Outcome<AddonHandle, LoadFailure> {
        val busy = drain(id = addon.id, targets = targets)
        if (busy != null) return refuse(id = addon.id, origin = origin, failure = LoadFailure.UnloadFailed(busy))
        return withContext(NonCancellable) {
            val _ = withdraw(targets)
            val loaded = load(addon = addon, origin = origin, configure = configure)
            settle(targets = targets, isLoaded = loaded is Outcome.Success)
            loaded
        }
    }

    private suspend fun settle(targets: List<Member<*, *>>, isLoaded: Boolean) {
        if (isLoaded) return targets.forEach { member -> lifecycle.release(member) }
        targets.forEach { member -> restore(member) }
    }

    private suspend fun restore(previous: Member<*, *>) {
        val member = previous.installation.record(environment.identity)
        val failure = refusalOf(member) ?: launch(member) ?: return
        lifecycle.release(member)
        environment.log.loadFailed(id = member.id, failure = failure)
    }

    private companion object {
        private const val SUBJECT: String = "addon"

        private fun <B : ValidatingBuilder<C>, C : Validatable> configurationOf(
            addon: Addon<B, C, *>,
            configure: B.() -> Unit,
        ): Outcome<C, ValidationReport> {
            val builder = addon.configuration()
            builder.configure()
            val report = builder.validate()
            if (!report.isValid) return Outcome.Failure(report)
            return Outcome.Success(builder.build())
        }
    }
}
