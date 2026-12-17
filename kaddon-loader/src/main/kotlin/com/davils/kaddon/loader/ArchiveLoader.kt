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

package com.davils.kaddon.loader

import com.davils.kaddon.archive.ArchiveReader
import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.core.Host
import com.davils.kaddon.core.UnloadFailure
import com.davils.kaddon.core.UnloadPolicy
import com.davils.kaddon.core.UnloadReport
import com.davils.kaddon.core.addon.AddonHandle
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.loader.internal.Loading
import com.davils.kaddon.loader.internal.MissingVerifier
import com.davils.kaddon.loader.visibility.Visibility
import com.davils.kaddon.manifest.Isolation
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.kheck.Logger

/**
 * Loads addon archives into class spaces of their own and starts their addons in [host], made by [archiveLoader].
 *
 * [load] reads the archive with [reader], verifies it with [verifier], checks the manifest, finds the class spaces of
 * the addons it requires, creates its [com.davils.kaddon.loader.space.ClassSpace], creates its entry point and
 * loads its addon into [host] with a [com.davils.kaddon.loader.space.SpaceOrigin]. Every refusal is a typed
 * [ArchiveLoadFailure], published as [LoaderEvent.Refused] once the archive was read, and every class space created
 * for an archive that is then refused is closed again. Nothing is read from a file.
 *
 * A released class space is watched in the scope of [host] with its time source: once it becomes unreachable,
 * [LoaderEvent.Collected] is published; if it is still reachable after [Timeouts.release], [LoaderEvent.Retained]
 * is published, logged as an error and counted in the meter `kaddon.loader.retained`.
 *
 * A class space is not a sandbox: an addon loaded here runs in the JVM of the host and can use the reflection,
 * threads, memory and native access the JVM gives it. Load only archives the verifier of the application vouches for;
 * code that cannot be trusted runs in a process of its own.
 *
 * Thread-safe: loads of different addons run concurrently; a second load of an addon while the first runs fails with
 * [ArchiveLoadFailure.Busy].
 *
 * @property host the host the addons run in.
 * @property verifier the verifier of every archive.
 * @property reader the reader of every archive.
 * @property visibility what the class spaces see besides their own classes and the exports of their dependencies.
 * @property timeouts how long a released class space is watched.
 * @property isolation the isolation this loader gives: [Isolation.InProcess] in the process of the application,
 *   which refuses an archive that asks for [Isolation.Process] with [ArchiveLoadFailure.RequiresProcess], or
 *   [Isolation.Process] in an addon process of its own, such as the client of `kaddon-process-client`, which loads
 *   archives of either isolation.
 * @since 1.0.0
 */
public class ArchiveLoader internal constructor(
    public val host: Host,
    public val verifier: ArchiveVerifier,
    public val reader: ArchiveReader,
    public val visibility: Visibility,
    public val timeouts: Timeouts,
    public val isolation: Isolation,
    private val logger: Logger,
) : Validatable {
    private val loading: Loading by lazy {
        Loading(
            host = host,
            reader = reader,
            verifier = verifier,
            visibility = visibility,
            timeouts = timeouts,
            isolation = isolation,
            logger = logger,
        )
    }

    /**
     * The ids of the addons this loader loaded whose class spaces were not released yet.
     *
     * @since 1.0.0
     */
    public val addons: Set<AddonId> get() = loading.addons

    /**
     * Loads the archive of [source] and starts its addon in [host].
     *
     * The addons the manifest requires must have been loaded by this loader and run, in a version the manifest
     * accepts; the class space sees the packages they export. An optional dependency that does not run is left out.
     * The constructor of the entry point and its `addon()` run with the context class loader set to the class space
     * and contained, without a timeout of their own.
     *
     * @param source where the bytes of the archive come from.
     * @return the handle of the running addon, or why the archive was not loaded.
     * @since 1.0.0
     */
    public suspend fun load(source: ArchiveSource): Outcome<AddonHandle, ArchiveLoadFailure> = loading.load(source)

    /**
     * Unloads the addon [id] from [host], as [Host.unload] does; once the host released its origin, its class space
     * is closed, leaves [addons] and is watched until it becomes unreachable.
     *
     * @param id the addon.
     * @param policy what happens to the addons that require it.
     * @return what was unloaded, or why nothing was.
     * @since 1.0.0
     */
    public suspend fun unload(
        id: AddonId,
        policy: UnloadPolicy = UnloadPolicy.Refuse,
    ): Outcome<UnloadReport, UnloadFailure> = host.unload(id = id, policy = policy)

    override fun ValidationScope.validate() {
        if (verifier === MissingVerifier) fail(::verifier, "is required", ViolationCodes.MISSING_VERIFIER)
    }

    /**
     * Shows the host, the verifier and the addons.
     *
     * @return the loader as text.
     * @since 1.0.0
     */
    override fun toString(): String = "ArchiveLoader(host=${host.identity.name}, verifier=$verifier, " +
        "isolation=$isolation, addons=$addons)"
}
