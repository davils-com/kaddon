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

package com.davils.kaddon.loader.fixture

import com.davils.kaddon.archive.verification.ArchiveVerifiers
import com.davils.kaddon.archive.verification.SignedArchiveVerifier
import com.davils.kaddon.archive.verification.TrustAnchors
import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonHandle
import com.davils.kaddon.loader.ArchiveLoaderBuilder
import com.davils.kaddon.loader.LoaderEvent
import com.davils.kaddon.loader.archiveLoader
import com.davils.kaddon.loader.space.ClassSpace
import com.davils.kaddon.loader.space.SpaceOrigin
import com.davils.kaddon.loader.visibility.PlatformAccessBuilder
import com.davils.kaddon.loader.visibility.SharedPackagesBuilder
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.ManifestBuilder
import com.davils.kaddon.testing.TestArchives
import com.davils.kaddon.testing.TestManifests
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.testHost
import com.davils.krypt.x509.path.TrustAnchor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.io.bytestring.ByteString

internal const val FIXTURES: String = "com.davils.kaddon.loader.fixture"
internal const val REASON: String = "addons built by the tests of the loader"

internal suspend fun withLoader(
    configure: ArchiveLoaderBuilder.(TestArchives) -> Unit = {},
    platform: PlatformAccessBuilder.() -> Unit = {},
    shared: SharedPackagesBuilder.() -> Unit = {},
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    block: suspend (Bench) -> Unit,
) {
    val scope = CoroutineScope(SupervisorJob() + dispatcher)
    try {
        val host = testHost(scope) {}
        host.start()
        val events = recorderOf(scope, host.events, LoaderEvent.TOPIC)
        val archives = TestArchives.create()
        val loader = archiveLoader(host) {
            verifier = ArchiveVerifiers.unverified(REASON, host.events)
            visibility {
                shared {
                    share(FIXTURES)
                    shared()
                }
                platform(platform)
            }
            configure(archives)
        }
        block(Bench(scope = scope, host = host, loader = loader, archives = archives, events = events))
    } finally {
        scope.cancel()
    }
}

internal fun manifestOf(
    id: String,
    version: String = TestManifests.VERSION,
    block: ManifestBuilder.() -> Unit = {},
): AddonManifest = TestManifests.manifest(id, version) {
    entry = entryNameOf(id)
    block()
}

internal fun entryNameOf(id: String): String = "$id.Entry"

internal fun Bench.archiveOf(
    manifest: AddonManifest,
    shape: EntryShape = EntryShape.Valid,
    entries: Map<String, ByteString> = emptyMap(),
): ByteString {
    val entry = entryClass(name = manifest.entry, id = manifest.id.value, shape = shape)
    return archives.archive(manifest, mapOf(entryOf(manifest.entry) to entry) + entries)
}

internal suspend fun Bench.spaceOf(
    id: String,
    entries: Map<String, ByteString> = emptyMap(),
    block: ManifestBuilder.() -> Unit = {},
): ClassSpace = spaceOf(loaded(id = id, entries = entries, block = block))

internal suspend fun Bench.loaded(
    id: String,
    entries: Map<String, ByteString> = emptyMap(),
    block: ManifestBuilder.() -> Unit = {},
): AddonHandle {
    registered(id) { plainAddon(id) }
    return loaded(archiveOf(manifestOf(id, block = block), entries = entries))
}

internal fun spaceOf(handle: AddonHandle): ClassSpace {
    val origin = checkNotNull(handle.origin as? SpaceOrigin) { "Not loaded by a loader" }
    return checkNotNull(origin.space) { "Released" }
}

internal fun signedVerifierOf(archives: TestArchives): SignedArchiveVerifier =
    SignedArchiveVerifier(anchors = TrustAnchors.of(listOf(TrustAnchor.of(archives.anchor))), revocation = null)

internal fun registered(id: String, addon: () -> Addon<*, *, *>) {
    Probes.register(id, addon)
}

internal fun probed(id: String): Probe {
    val probe = Probe()
    Probes.register(id) { probeAddon(id, probe) }
    return probe
}
