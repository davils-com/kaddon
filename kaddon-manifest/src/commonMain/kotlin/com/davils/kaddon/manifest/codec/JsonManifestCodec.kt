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
import com.davils.kaddon.manifest.Limits
import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.manifest.internal.ManifestDraft
import com.davils.kaddon.manifest.internal.readDraft
import com.davils.kaddon.manifest.internal.writeManifest
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.validation.validate
import kotlinx.io.bytestring.ByteString

/**
 * The JSON codec of manifests, by RFC 8259 in the strict form of I-JSON.
 *
 * [decode] reads with the strict and bounded parser of krypt-jose: at most [Limits.MAX_BYTES] bytes of UTF-8 without a
 * byte order mark, at most [Limits.MAX_DEPTH] levels, [Limits.MAX_ENTRIES] elements or members and
 * [Limits.MAX_STRING_LENGTH] characters per text. It refuses a member name twice, a member the schema does not know, a
 * missing required member, a value of the wrong type, `null` and a schema other than [Manifests.SCHEMA], and validates
 * the content like [com.davils.kaddon.manifest.addonManifest].
 * Absent optional members are `null` or empty, an absent `isolation` is `in-process` and an absent `optional` of a
 * dependency is `false`.
 *
 * [encode] writes the canonical form: the members of every object sorted by name, exports and capabilities sorted,
 * dependencies in their order, ranges and versions in their canonical text, no whitespace and no absent member.
 * Equal manifests encode to the same bytes.
 *
 * Stateless and thread-safe.
 *
 * @constructor Creates the codec.
 * @since 1.0.0
 */
public class JsonManifestCodec : ManifestCodec {
    /**
     * Reads a manifest from JSON [bytes].
     *
     * @param bytes the encoded manifest, possibly from an attacker.
     * @return the valid manifest, or [ManifestFailure.TooLarge], [ManifestFailure.Malformed],
     *   [ManifestFailure.UnsupportedSchema] or [ManifestFailure.Invalid].
     * @since 1.0.0
     */
    override fun decode(bytes: ByteString): Outcome<AddonManifest, ManifestFailure> =
        readDraft(bytes).flatMap(::checked)

    /**
     * Writes [manifest] as canonical JSON.
     *
     * @param manifest the manifest.
     * @return the UTF-8 bytes.
     * @since 1.0.0
     */
    override fun encode(manifest: AddonManifest): ByteString = writeManifest(manifest)

    /**
     * Shows the codec.
     *
     * @return `JsonManifestCodec`.
     * @since 1.0.0
     */
    override fun toString(): String = "JsonManifestCodec"

    private companion object {
        private const val SUBJECT: String = "addon manifest"

        private fun checked(draft: ManifestDraft): Outcome<AddonManifest, ManifestFailure> {
            val report = draft.validate(SUBJECT)
            if (!report.isValid) return Outcome.Failure(ManifestFailure.Invalid(report))
            return Outcome.Success(draft.manifest)
        }
    }
}
