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

package com.davils.kaddon.archive

import com.davils.kaddon.manifest.AddonManifest
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableMap
import kotlinx.io.bytestring.ByteString

/**
 * An addon archive read in memory by [ArchiveReader.read]: its bytes, their digest, its entries and the manifest of
 * its addon. Only Kaddon creates one, and only from an archive that kept every limit and rule of the reader.
 *
 * The entries are exactly those the reader parsed from the local headers of the archive, front to back, as a
 * `ZipInputStream` sees them; the central directory, which other tools read, is never consulted. A verifier checks
 * these entries, and the loader serves these entries and nothing else, so verification and loading see one view of
 * the archive.
 *
 * Immutable and thread-safe. Its entries come from the archive and may be hostile until a verifier accepted it.
 *
 * @property bytes every byte of the archive.
 * @property digest the SHA-256 digest of [bytes].
 * @property manifest the manifest of the addon, read from [com.davils.kaddon.manifest.Manifests.PATH].
 * @since 1.0.0
 */
public class Archive internal constructor(
    public val bytes: ByteString,
    public val digest: ArchiveDigest,
    entries: Map<String, ByteString>,
    public val manifest: AddonManifest,
) {
    /**
     * The entries by name, in the order of the archive; directories are left out.
     *
     * @since 1.0.0
     */
    public val entries: Map<String, ByteString> = entries.immutableMap()

    /**
     * Shows the digest, the number of entries and the addon.
     *
     * @return the archive as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "Archive(digest=$digest, entries=${entries.size}, addon=${manifest.id}, version=${manifest.version})"
}
