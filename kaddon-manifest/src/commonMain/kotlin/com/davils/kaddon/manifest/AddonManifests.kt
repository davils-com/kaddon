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

package com.davils.kaddon.manifest

import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.version.SemanticVersion

/**
 * Describes the manifest of a packaged addon and validates it at once.
 *
 * ```
 * val manifest = addonManifest(AddonId("com.acme.billing"), SemanticVersion.parse("1.2.0")) {
 *     name = "Billing"
 *     entry = "com.acme.billing.BillingAddon"
 *     requires(AddonId("com.acme.ledger"), SemanticVersionRange.parse("^1.0"))
 *     export("com.acme.billing.api")
 *     uses(Capability("storage.read"))
 * }
 * ```
 *
 * @param id the id of the addon.
 * @param version the version of the addon.
 * @param block describes the manifest.
 * @return the manifest.
 * @throws com.davils.kore.core.validation.report.ValidationException if the manifest is invalid; its report names
 *   every problem with a code of [ViolationCodes].
 * @since 1.0.0
 */
public fun addonManifest(id: AddonId, version: SemanticVersion, block: ManifestBuilder.() -> Unit): AddonManifest {
    val builder = ManifestBuilder(id = id, version = version)
    builder.block()
    return builder.build()
}
