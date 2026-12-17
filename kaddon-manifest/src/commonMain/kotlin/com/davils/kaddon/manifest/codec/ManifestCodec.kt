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

package com.davils.kaddon.manifest.codec

import com.davils.kaddon.manifest.AddonManifest
import com.davils.kore.core.outcome.Outcome
import kotlinx.io.bytestring.ByteString

/**
 * Reads and writes the manifest of a packaged addon.
 *
 * An implementation is stateless and thread-safe, refuses every input it cannot read completely with a
 * [ManifestFailure] instead of throwing, and writes the same bytes for equal manifests.
 *
 * @since 1.0.0
 */
public interface ManifestCodec {
    /**
     * Reads a manifest from [bytes].
     *
     * @param bytes the encoded manifest, possibly from an attacker.
     * @return the valid manifest, or why it was refused.
     * @since 1.0.0
     */
    public fun decode(bytes: ByteString): Outcome<AddonManifest, ManifestFailure>

    /**
     * Writes [manifest], which [decode] reads back to an equal manifest.
     *
     * @param manifest the manifest.
     * @return the encoded manifest.
     * @since 1.0.0
     */
    public fun encode(manifest: AddonManifest): ByteString
}
