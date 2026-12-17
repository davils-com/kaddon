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

package com.davils.kaddon.testing

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.ManifestBuilder
import com.davils.kaddon.manifest.addonManifest
import com.davils.kaddon.manifest.codec.JsonManifestCodec
import com.davils.kore.core.version.SemanticVersion
import kotlinx.io.bytestring.ByteString

/**
 * Manifests for tests, with defaults for the parts every manifest needs.
 *
 * @since 1.0.0
 */
public object TestManifests {
    /**
     * The entry point every test manifest names unless its block names another.
     *
     * @since 1.0.0
     */
    public const val ENTRY: String = "com.davils.kaddon.testing.TestEntry"

    /**
     * The version of a test manifest unless its caller names another.
     *
     * @since 1.0.0
     */
    public const val VERSION: String = "1.0.0"

    /**
     * Describes the manifest of the addon [id] in [version], named after its id with the entry point [ENTRY], and
     * changed by [block].
     *
     * @param id the id of the addon, an [AddonId] such as `com.acme.billing`.
     * @param version the version, a semantic version such as `1.2.0`.
     * @param block describes the rest of the manifest.
     * @return the manifest.
     * @throws IllegalArgumentException if [id] is no [AddonId] or [version] no semantic version.
     * @throws com.davils.kore.core.validation.report.ValidationException if the manifest is invalid.
     * @since 1.0.0
     */
    public fun manifest(id: String, version: String = VERSION, block: ManifestBuilder.() -> Unit = {}): AddonManifest =
        addonManifest(AddonId(id), SemanticVersion.parse(version)) {
            name = id
            entry = ENTRY
            block()
        }

    /**
     * Returns [manifest] as the bytes of its canonical JSON, as an archive holds it at
     * [com.davils.kaddon.manifest.Manifests.PATH].
     *
     * @param manifest the manifest.
     * @return the bytes.
     * @since 1.0.0
     */
    public fun encoded(manifest: AddonManifest): ByteString = JsonManifestCodec().encode(manifest)
}
