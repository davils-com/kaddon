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
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.manifest.ManifestDependency
import com.davils.kaddon.manifest.Vendor
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.core.version.SemanticVersionRange

internal data class Declared(
    val id: AddonId,
    val version: SemanticVersion,
    val name: String,
    val description: String?,
    val vendor: Vendor?,
    val license: String?,
    val host: SemanticVersionRange?,
    val api: SemanticVersionRange,
    val entry: String,
    val dependencies: List<ManifestDependency>,
    val exports: List<String>,
    val capabilities: List<Capability>,
    val isolation: Isolation,
)
