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
import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.manifest.ManifestBuilder
import com.davils.kaddon.manifest.addonManifest
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.core.version.SemanticVersionRange
import io.kotest.property.Arb
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.alphanumeric
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.az
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.orNull
import io.kotest.property.arbitrary.set
import io.kotest.property.arbitrary.string

private const val MAX_PART: Int = 20
private const val MAX_ITEMS: Int = 5

private val labels: Arb<String> = Arb.string(minSize = 1, maxSize = 6, codepoints = Codepoint.az())

private val ids: Arb<AddonId> = Arb.list(labels, range = 2..3).map { parts -> AddonId(parts.joinToString(".")) }

private val versions: Arb<SemanticVersion> = arbitrary {
    val major = Arb.int(0..MAX_PART).bind()
    val minor = Arb.int(0..MAX_PART).bind()
    val patch = Arb.int(0..MAX_PART).bind()
    SemanticVersion(major = major, minor = minor, patch = patch)
}

private val rangeTexts: Arb<String> =
    Arb.element("^1.0", ">=1.2.0 <3", "[1.0,2.0),[3.0,)", "1.x", "~2.1.4", "*", "1.0.0-rc.1 || 0.9.0 - 1.0.0")

private val ranges: Arb<SemanticVersionRange> = rangeTexts.map(SemanticVersionRange::parse)

private val names: Arb<String> = Arb.string(minSize = 1, maxSize = 40, codepoints = Codepoint.alphanumeric())

private val packages: Arb<String> = Arb.list(labels, range = 1..3).map { parts -> "com.${parts.joinToString(".")}" }

private val licenses: Arb<String> = Arb.element("MIT", "Apache-2.0", "GPL-2.0-or-later WITH Classpath-exception-2.0")

private fun <T> distinct(values: Arb<T>): Arb<Set<T>> = Arb.set(values, range = 0..MAX_ITEMS)

internal val manifests: Arb<AddonManifest> = arbitrary {
    val id = ids.bind()
    val others = distinct(ids).bind() - id
    val shares = distinct(packages).bind()
    val capabilities = distinct(labels).bind()
    val described = names.orNull().bind()
    val licensed = licenses.orNull().bind()
    val vendorName = names.orNull().bind()
    val hostRange = ranges.orNull().bind()
    val apiRange = ranges.bind()
    val runs = Arb.enum<Isolation>().bind()
    val isOptional = Arb.boolean().bind()
    val dependencyRange = ranges.bind()
    val shown = names.bind()
    addonManifest(id, versions.bind()) {
        name = shown
        entry = "com.acme.Entry"
        description = described
        license = licensed
        host = hostRange
        api = apiRange
        isolation = runs
        vendorName?.let { vendor -> vendor(name = vendor, url = "https://$vendor.example") }
        others.forEach { other -> dependOn(other, dependencyRange, isOptional) }
        shares.forEach(::export)
        capabilities.forEach { capability -> uses(Capability("test.$capability")) }
    }
}

private fun ManifestBuilder.dependOn(id: AddonId, range: SemanticVersionRange, isOptional: Boolean) {
    if (isOptional) return optional(id, range)
    requires(id, range)
}
