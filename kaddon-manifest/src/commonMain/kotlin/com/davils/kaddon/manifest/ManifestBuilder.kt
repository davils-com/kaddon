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
import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.manifest.internal.Declared
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.core.version.SemanticVersionRange

/**
 * Describes the manifest of a packaged addon for [addonManifest].
 *
 * Every problem is reported at once when the manifest is built: a blank or overlong text, a license or an address
 * that is not one, an entry point that is no class name, a range that holds no version, a dependency on the addon
 * itself or the same dependency, export or capability twice, and more than [Limits.MAX_ENTRIES] of them.
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ManifestBuilder internal constructor(private val id: AddonId, private val version: SemanticVersion) :
    ValidatingBuilder<AddonManifest>() {
    private var vendor: Vendor? = null
    private val dependencies: MutableList<ManifestDependency> = mutableListOf()
    private val exports: MutableList<String> = mutableListOf()
    private val capabilities: MutableList<Capability> = mutableListOf()

    override val subject: String get() = "addon manifest"

    /**
     * The name of the addon; required.
     *
     * @since 1.0.0
     */
    public var name: String = ""
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * What the addon does; `null` by default.
     *
     * @since 1.0.0
     */
    public var description: String? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The license of the addon as an SPDX license expression, such as `Apache-2.0`; `null` by default.
     *
     * @since 1.0.0
     */
    public var license: String? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The versions of the embedding application the addon works with; `null`, the default, for every version.
     *
     * @since 1.0.0
     */
    public var host: SemanticVersionRange? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The versions of the API of Kaddon the addon is built against; `^1.0.0` of [ApiVersion.CURRENT] by default.
     *
     * @since 1.0.0
     */
    public var api: SemanticVersionRange = SemanticVersionRange.caret(ApiVersion.CURRENT)
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The binary name of the class that is the entry point of the addon; required.
     *
     * @since 1.0.0
     */
    public var entry: String = ""
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Where the addon runs; [Isolation.InProcess] by default.
     *
     * @since 1.0.0
     */
    public var isolation: Isolation = Isolation.InProcess
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Names the vendor of the addon, replacing a vendor named before.
     *
     * @param name the name of the vendor.
     * @param url the `https` address of the vendor, or `null`.
     * @since 1.0.0
     */
    public fun vendor(name: String, url: String? = null) {
        checkOpen()
        vendor = Vendor(name = name, url = url)
    }

    /**
     * Declares that the addon requires the addon [id] in [range].
     *
     * @param id the addon required.
     * @param range the versions of it the addon works with; every version by default.
     * @since 1.0.0
     */
    public fun requires(id: AddonId, range: SemanticVersionRange = SemanticVersionRange.ANY) {
        depend(ManifestDependency(id = id, range = range, isOptional = false))
    }

    /**
     * Declares that the addon works with the addon [id] in [range] when it is there, and without it otherwise.
     *
     * @param id the addon used when it is there.
     * @param range the versions of it the addon works with; every version by default.
     * @since 1.0.0
     */
    public fun optional(id: AddonId, range: SemanticVersionRange = SemanticVersionRange.ANY) {
        depend(ManifestDependency(id = id, range = range, isOptional = true))
    }

    /**
     * Exports the package [name] to the addons that require this addon.
     *
     * @param name the name of the package, such as `com.acme.billing.api`.
     * @since 1.0.0
     */
    public fun export(name: String) {
        checkOpen()
        if (exports.size > Limits.MAX_ENTRIES) return
        exports += name
    }

    /**
     * Declares that the addon uses [capability], which the grant policy of the host decides on.
     *
     * @param capability the capability.
     * @since 1.0.0
     */
    public fun uses(capability: Capability) {
        checkOpen()
        if (capabilities.size > Limits.MAX_ENTRIES) return
        capabilities += capability
    }

    override fun assemble(): AddonManifest = AddonManifest(
        Declared(
            id = id,
            version = version,
            name = name,
            description = description,
            vendor = vendor,
            license = license,
            host = host,
            api = api,
            entry = entry,
            dependencies = dependencies.toList(),
            exports = exports.toList(),
            capabilities = capabilities.toList(),
            isolation = isolation,
        ),
    )

    private fun depend(dependency: ManifestDependency) {
        checkOpen()
        if (dependencies.size > Limits.MAX_ENTRIES) return
        dependencies += dependency
    }
}
