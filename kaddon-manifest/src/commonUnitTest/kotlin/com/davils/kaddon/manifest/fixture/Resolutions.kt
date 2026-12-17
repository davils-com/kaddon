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

package com.davils.kaddon.manifest.fixture

import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.ApiVersion
import com.davils.kaddon.manifest.ManifestBuilder
import com.davils.kaddon.manifest.resolution.DefaultResolver
import com.davils.kaddon.manifest.resolution.InstalledAddon
import com.davils.kaddon.manifest.resolution.Resolution
import com.davils.kore.core.version.SemanticVersion

internal const val ALPHA: String = "acme.alpha"
internal const val BETA: String = "acme.beta"
internal const val GAMMA: String = "acme.gamma"
internal const val DELTA: String = "acme.delta"

internal val HOST: SemanticVersion = SemanticVersion(major = 2, minor = 1, patch = 0)

internal fun candidateOf(id: String, version: String, depends: ManifestBuilder.() -> Unit = {}): AddonManifest =
    manifestOf(id = id, version = version, block = depends)

internal fun installedOf(id: String, version: String): InstalledAddon = InstalledAddon(idOf(id), versionOf(version))

internal fun resolutionOf(
    vararg candidates: AddonManifest,
    installed: List<InstalledAddon> = emptyList(),
    host: SemanticVersion? = HOST,
    api: SemanticVersion = ApiVersion.CURRENT,
): Resolution = DefaultResolver().resolve(
    candidates = candidates.asList(),
    installed = installed,
    host = host,
    api = api,
)

internal fun resolutionOfAll(candidates: List<AddonManifest>): Resolution = DefaultResolver().resolve(
    candidates = candidates,
    installed = emptyList(),
    host = HOST,
)

internal fun selectedOf(resolution: Resolution): List<String> =
    resolution.selected.map { manifest -> "${manifest.id}@${manifest.version}" }
