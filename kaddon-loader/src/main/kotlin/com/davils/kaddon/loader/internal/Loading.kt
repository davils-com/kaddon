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

package com.davils.kaddon.loader.internal

import com.davils.kaddon.archive.Archive
import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.archive.ArchiveReader
import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.archive.verification.Verification
import com.davils.kaddon.core.Host
import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonHandle
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.loader.ArchiveLoadFailure
import com.davils.kaddon.loader.LoaderEvent
import com.davils.kaddon.loader.Timeouts
import com.davils.kaddon.loader.space.ClassSpace
import com.davils.kaddon.loader.space.SpaceOrigin
import com.davils.kaddon.loader.visibility.Visibility
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.ApiVersion
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.manifest.ManifestDependency
import com.davils.konfetti.core.publish.Emitter
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableSet
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.getOrElse
import com.davils.kore.core.outcome.map
import com.davils.kore.core.outcome.mapFailure
import com.davils.kore.core.outcome.onSuccess
import com.davils.kore.kheck.Logger
import kotlinx.io.bytestring.ByteString
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.jar.Manifest

private const val JAR_MANIFEST: String = "META-INF/MANIFEST.MF"

internal class Loading(
    private val host: Host,
    private val reader: ArchiveReader,
    private val verifier: ArchiveVerifier,
    private val visibility: Visibility,
    timeouts: Timeouts,
    private val isolation: Isolation,
    logger: Logger,
) {
    private val emitter: Emitter<LoaderEvent> = Emitter(host.events, LoaderEvent.TOPIC)
    private val log: LoaderLog = LoaderLog(logger)
    private val meters: LoaderMeters = LoaderMeters(registry = host.meters, host = host.identity.name)
    private val platform: PlatformPackages = PlatformPackages(visibility.platform)
    private val detector: LeakDetector = LeakDetector(
        scope = host.scope,
        timeSource = host.timeSource,
        timeouts = timeouts,
        emitter = emitter,
        log = log,
        meters = meters,
    )
    private val loaded: MutableMap<AddonId, Loaded> = ConcurrentHashMap()
    private val reserved: MutableSet<AddonId> = ConcurrentHashMap.newKeySet()
    private val release: SpaceRelease = SpaceRelease { origin, space -> released(origin, space) }

    val addons: Set<AddonId> get() = loaded.keys.immutableSet()

    suspend fun load(source: ArchiveSource): Outcome<AddonHandle, ArchiveLoadFailure> {
        val read = reader.read(source)
        val archive = read.getOrElse { failure -> return Outcome.Failure(ArchiveLoadFailure.NotRead(failure)) }
        val verified = reader.verify(archive, verifier)
        val outcome = verified.mapFailure(ArchiveLoadFailure::NotVerified)
        val loadedArchive = outcome.flatMap { verification -> admitted(archive, verification) }
        val failure = loadedArchive.failureOrNull()
        if (failure != null) refused(archive.digest, failure)
        return loadedArchive
    }

    private suspend fun admitted(
        archive: Archive,
        verification: Verification,
    ): Outcome<AddonHandle, ArchiveLoadFailure> {
        val manifest = archive.manifest
        val refusal = problemOf(manifest) ?: reservationOf(manifest.id)
        if (refusal != null) return Outcome.Failure(refusal)
        try {
            return reservedLoad(archive, verification)
        } finally {
            reserved.remove(manifest.id)
        }
    }

    private fun problemOf(manifest: AddonManifest): ArchiveLoadFailure? {
        val isProcess = manifest.isolation == Isolation.Process && isolation != Isolation.Process
        if (isProcess) return ArchiveLoadFailure.RequiresProcess
        val isCompatible = manifest.api.contains(ApiVersion.CURRENT)
        val api = ArchiveLoadFailure.IncompatibleApi(manifest.api).takeUnless { isCompatible }
        return api ?: hostProblemOf(manifest)
    }

    private fun hostProblemOf(manifest: AddonManifest): ArchiveLoadFailure? {
        val range = manifest.host ?: return null
        return ArchiveLoadFailure.IncompatibleHost(range).takeUnless { range.contains(host.identity.version) }
    }

    private fun reservationOf(id: AddonId): ArchiveLoadFailure? {
        val isReserved = reserved.add(id)
        return ArchiveLoadFailure.Busy(id).takeUnless { isReserved }
    }

    private suspend fun reservedLoad(
        archive: Archive,
        verification: Verification,
    ): Outcome<AddonHandle, ArchiveLoadFailure> {
        val manifest = archive.manifest
        if (manifest.id in loaded) return Outcome.Failure(ArchiveLoadFailure.Duplicate(manifest.id))
        val imports = importsOf(manifest)
        val space = imports.flatMap { found ->
            spaceOf(archive = archive, verification = verification, imports = found)
        }
        return space.flatMap { created -> started(space = created, archive = archive) }
    }

    private fun spaceOf(
        archive: Archive,
        verification: Verification,
        imports: Map<String, ClassSpace>,
    ): Outcome<ClassSpace, ArchiveLoadFailure> {
        val served = servedOf(archive)
        val policy = DeclaredVisibility(
            platform = platform,
            shared = visibility.shared,
            imports = imports,
            own = packagesOf(served),
        )
        val conflict = conflictOf(policy, served.keys)
        if (conflict != null) return Outcome.Failure(conflict)
        val content = contentOf(archive = archive, served = served, verification = verification)
        return content.map { found ->
            ClassSpace(
                addon = archive.manifest.id,
                digest = archive.digest,
                visibility = policy,
                content = found,
                hostLoader = visibility.hostLoader,
                denials = Denials(addon = archive.manifest.id, emitter = emitter, log = log, meters = meters),
            )
        }
    }

    private fun contentOf(
        archive: Archive,
        served: Map<String, ByteString>,
        verification: Verification,
    ): Outcome<SpaceContent, ArchiveLoadFailure> {
        val jarManifest = isolated { jarManifestOf(archive) }
        val manifest = jarManifest.getOrElse { return Outcome.Failure(ArchiveLoadFailure.MalformedJarManifest) }
        return signedContentOf(archive = archive, served = served, verification = verification, manifest = manifest)
    }

    private fun signedContentOf(
        archive: Archive,
        served: Map<String, ByteString>,
        verification: Verification,
        manifest: Manifest?,
    ): Outcome<SpaceContent, ArchiveLoadFailure> {
        val signers = isolated { codeSignersOf(verification.signers) }
        val codeSigners = signers.getOrElse { return Outcome.Failure(ArchiveLoadFailure.UnreadableSigners) }
        val content = SpaceContent(
            entries = served,
            hex = archive.digest.hex,
            signers = codeSigners,
            manifest = manifest,
        )
        return Outcome.Success(content)
    }

    private suspend fun started(space: ClassSpace, archive: Archive): Outcome<AddonHandle, ArchiveLoadFailure> {
        val manifest = archive.manifest
        val origin = SpaceOrigin(space, release)
        val entry = entryOf(space = space, origin = origin, manifest = manifest)
        if (entry.failureOrNull() != null) origin.release()
        return entry.flatMap { addon ->
            loaded[manifest.id] = Loaded(origin = origin, manifest = manifest, packages = packagesOf(servedOf(archive)))
            hosted(addon = addon, origin = origin)
        }
    }

    private suspend fun hosted(addon: Addon<*, *, *>, origin: SpaceOrigin): Outcome<AddonHandle, ArchiveLoadFailure> {
        val hosted = host.load(addon = addon, origin = origin)
        val outcome = hosted.mapFailure(ArchiveLoadFailure::NotLoaded)
        return outcome.onSuccess { _ -> log.loaded(origin.addon, origin.digest) }
    }

    private fun importsOf(manifest: AddonManifest): Outcome<Map<String, ClassSpace>, ArchiveLoadFailure> {
        val imports = mutableMapOf<String, ClassSpace>()
        manifest.dependencies.forEach { dependency ->
            val found = importOf(manifest.id, dependency).getOrElse { failure -> return Outcome.Failure(failure) }
            imports += found
        }
        return Outcome.Success(imports)
    }

    private fun importOf(
        id: AddonId,
        dependency: ManifestDependency,
    ): Outcome<Map<String, ClassSpace>, ArchiveLoadFailure> {
        val found = loaded[dependency.id]
        val space = found?.let(::runningSpaceOf)
        if (found == null || space == null) {
            return skippedOr(dependency, ArchiveLoadFailure.MissingDependency(addon = id, dependency = dependency.id))
        }
        return exportsOf(id = id, dependency = dependency, found = found, space = space)
    }

    private fun exportsOf(
        id: AddonId,
        dependency: ManifestDependency,
        found: Loaded,
        space: ClassSpace,
    ): Outcome<Map<String, ClassSpace>, ArchiveLoadFailure> {
        if (!dependency.range.contains(found.manifest.version)) {
            val failure = ArchiveLoadFailure.IncompatibleDependency(addon = id, dependency = dependency.id)
            return skippedOr(dependency, failure)
        }
        val exported = found.manifest.exports.filter { name -> name in found.packages }
        return Outcome.Success(exported.associateWith { _ -> space })
    }

    private fun runningSpaceOf(found: Loaded): ClassSpace? {
        val handles = host.handles.value
        val isRunning = handles.any { handle ->
            handle.origin === found.origin && handle.state.value == AddonState.Running
        }
        if (!isRunning) return null
        return found.origin.space
    }

    private fun released(origin: SpaceOrigin, space: ClassSpace) {
        val _ = loaded.values.removeIf { found -> found.origin === origin }
        detector.watch(space)
    }

    private fun refused(digest: ArchiveDigest, failure: ArchiveLoadFailure) {
        val _ = emitter.emit { LoaderEvent.Refused(digest, failure) }
        log.refused(digest, failure)
    }

    private companion object {
        private fun servedOf(archive: Archive): Map<String, ByteString> = archive.entries.filterKeys(::isServed)

        private fun packagesOf(served: Map<String, ByteString>): Set<String> =
            served.keys.mapNotNullTo(mutableSetOf(), ::resourcePackageOf)

        private fun skippedOr(
            dependency: ManifestDependency,
            failure: ArchiveLoadFailure,
        ): Outcome<Map<String, ClassSpace>, ArchiveLoadFailure> {
            if (dependency.isOptional) return Outcome.Success(emptyMap())
            return Outcome.Failure(failure)
        }

        private fun conflictOf(policy: DeclaredVisibility, entries: Set<String>): ArchiveLoadFailure? {
            val packages = entries.mapNotNullTo(linkedSetOf()) { entry -> classOf(entry)?.let(::packageOf) }
            return packages.firstNotNullOfOrNull { name ->
                policy.conflictOf(name)?.let { conflict -> ArchiveLoadFailure.Conflict(shown(name), conflict) }
            }
        }

        private fun jarManifestOf(archive: Archive): Manifest? {
            val bytes = archive.entries[JAR_MANIFEST] ?: return null
            return Manifest(ByteArrayInputStream(bytes.toByteArray()))
        }
    }
}
