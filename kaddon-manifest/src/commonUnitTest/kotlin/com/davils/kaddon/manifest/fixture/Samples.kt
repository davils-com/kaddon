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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.ManifestBuilder
import com.davils.kaddon.manifest.addonManifest
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.core.version.SemanticVersionRange
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.decodeToString
import kotlinx.io.bytestring.encodeToByteString

internal const val BILLING: String = "com.acme.billing"
internal const val LEDGER: String = "com.acme.ledger"
internal const val ENTRY: String = "com.acme.billing.BillingAddon"
internal const val NAME: String = "Billing"

internal fun idOf(text: String): AddonId = AddonId(text)

internal fun versionOf(text: String): SemanticVersion = SemanticVersion.parse(text)

internal fun rangeOf(text: String): SemanticVersionRange = SemanticVersionRange.parse(text)

internal fun manifestOf(
    id: String = BILLING,
    version: String = "1.0.0",
    block: ManifestBuilder.() -> Unit = {},
): AddonManifest = addonManifest(idOf(id), versionOf(version)) {
    name = NAME
    entry = ENTRY
    block()
}

internal fun bytesOf(json: String): ByteString = json.encodeToByteString()

internal fun textOf(bytes: ByteString): String = bytes.decodeToString()
