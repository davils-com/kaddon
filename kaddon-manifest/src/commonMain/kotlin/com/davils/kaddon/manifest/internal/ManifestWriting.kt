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

import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.ManifestDependency
import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.manifest.Vendor
import com.davils.krypt.jose.JsonValue
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString

internal fun writeManifest(manifest: AddonManifest): ByteString {
    val capabilities = manifest.capabilities.map { capability -> capability.name }
    val members = mutableListOf(
        JsonNames.API to text(manifest.api.toString()),
        JsonNames.CAPABILITIES to sortedTexts(capabilities),
        JsonNames.DEPENDENCIES to JsonValue.Array(manifest.dependencies.map(::dependencyOf)),
        JsonNames.ENTRY to text(manifest.entry),
        JsonNames.EXPORTS to sortedTexts(manifest.exports),
        JsonNames.ID to text(manifest.id.value),
        JsonNames.ISOLATION to text(JsonNames.nameOf(manifest.isolation)),
        JsonNames.NAME to text(manifest.name),
        JsonNames.SCHEMA to JsonValue.Integer(Manifests.SCHEMA.toLong()),
        JsonNames.VERSION to text(manifest.version.toString()),
    )
    manifest.description?.let { description -> members += JsonNames.DESCRIPTION to text(description) }
    manifest.vendor?.let { vendor -> members += JsonNames.VENDOR to vendorOf(vendor) }
    manifest.license?.let { license -> members += JsonNames.LICENSE to text(license) }
    manifest.host?.let { host -> members += JsonNames.HOST to text(host.toString()) }
    val document = canonical(members)
    return document.encode().encodeToByteString()
}

private fun dependencyOf(dependency: ManifestDependency): JsonValue = canonical(
    listOf(
        JsonNames.ID to text(dependency.id.value),
        JsonNames.OPTIONAL to JsonValue.Bool(dependency.isOptional),
        JsonNames.RANGE to text(dependency.range.toString()),
    ),
)

private fun vendorOf(vendor: Vendor): JsonValue {
    val members = listOfNotNull(
        JsonNames.NAME to text(vendor.name),
        vendor.url?.let { url -> JsonNames.URL to text(url) },
    )
    return canonical(members)
}

private fun canonical(members: List<Pair<String, JsonValue>>): JsonValue.Object =
    JsonValue.Object(members.sortedBy { (name, _) -> name })

private fun sortedTexts(texts: Collection<String>): JsonValue = JsonValue.Array(texts.sorted().map(::text))

private fun text(value: String): JsonValue = JsonValue.Text(value)
