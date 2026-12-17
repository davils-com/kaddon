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

package com.davils.kaddon.manifest.internal

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.manifest.ManifestDependency
import com.davils.kaddon.manifest.ViolationCodes
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.core.version.SemanticVersionRange

internal class ManifestDraft(private val texts: DraftTexts) : Validatable {
    private val id: AddonId? = AddonId.parseOrNull(texts.id)
    private val version: SemanticVersion? = SemanticVersion.parseOrNull(texts.version)
    private val api: SemanticVersionRange? = SemanticVersionRange.parseOrNull(texts.api)
    private val host: SemanticVersionRange? = texts.host?.let(SemanticVersionRange::parseOrNull)
    private val isolation: Isolation? = isolationOf(texts.isolation)
    private val dependencies: List<ManifestDependency> = texts.dependencies.mapNotNull(::dependencyOf)
    private val capabilities: List<Capability> = texts.capabilities.mapNotNull(Capability::parseOrNull)
    private val isHostReadable: Boolean = texts.host == null || host != null
    private val areListsReadable: Boolean =
        dependencies.size == texts.dependencies.size && capabilities.size == texts.capabilities.size
    private val isReadable: Boolean = null !in listOf(id, version, api, isolation) && isHostReadable && areListsReadable

    val manifest: AddonManifest = AddonManifest(
        Declared(
            id = id ?: PLACEHOLDER_ID,
            version = version ?: PLACEHOLDER_VERSION,
            name = texts.name,
            description = texts.description,
            vendor = texts.vendor,
            license = texts.license,
            host = host,
            api = api ?: SemanticVersionRange.ANY,
            entry = texts.entry,
            dependencies = dependencies,
            exports = texts.exports,
            capabilities = capabilities,
            isolation = isolation ?: Isolation.InProcess,
        ),
    )

    override fun ValidationScope.validate() {
        if (id == null) fail(DraftTexts::id, ID_MESSAGE, ViolationCodes.INVALID_ID)
        if (version == null) fail(DraftTexts::version, VERSION_MESSAGE, ViolationCodes.INVALID_VERSION)
        if (api == null) fail(DraftTexts::api, RANGE_MESSAGE, ViolationCodes.INVALID_RANGE)
        if (!isHostReadable) fail(DraftTexts::host, RANGE_MESSAGE, ViolationCodes.INVALID_RANGE)
        if (isolation == null) fail(DraftTexts::isolation, ISOLATION_MESSAGE, ViolationCodes.INVALID_ISOLATION)
        each(DraftTexts::dependencies, texts.dependencies) { dependency ->
            if (AddonId.parseOrNull(dependency.id) == null) {
                fail(DraftDependency::id, ID_MESSAGE, ViolationCodes.INVALID_ID)
            }
            if (SemanticVersionRange.parseOrNull(dependency.range) == null) {
                fail(DraftDependency::range, RANGE_MESSAGE, ViolationCodes.INVALID_RANGE)
            }
        }
        each(DraftTexts::capabilities, texts.capabilities) { capability ->
            if (Capability.parseOrNull(capability) == null) fail(CAPABILITY_MESSAGE, ViolationCodes.INVALID_CAPABILITY)
        }
        if (!isReadable) return
        with(manifest) { validate() }
    }

    private companion object {
        private val PLACEHOLDER_ID: AddonId = AddonId("unread.addon")

        private val PLACEHOLDER_VERSION: SemanticVersion = SemanticVersion(major = 0, minor = 0, patch = 0)

        private const val ID_MESSAGE: String = "must be an addon id, such as com.acme.billing"

        private const val VERSION_MESSAGE: String = "must be a semantic version, such as 1.2.0"

        private const val RANGE_MESSAGE: String = "must be a range of semantic versions, such as ^1.2.0"

        private const val ISOLATION_MESSAGE: String = "must be in-process or process"

        private const val CAPABILITY_MESSAGE: String = "must be a capability, such as storage.read"

        private fun isolationOf(text: String?): Isolation? {
            if (text == null) return Isolation.InProcess
            return JsonNames.ISOLATIONS[text]
        }

        private fun dependencyOf(draft: DraftDependency): ManifestDependency? {
            val id = AddonId.parseOrNull(draft.id)
            val range = SemanticVersionRange.parseOrNull(draft.range)
            if (id == null || range == null) return null
            return ManifestDependency(id = id, range = range, isOptional = draft.isOptional)
        }
    }
}
