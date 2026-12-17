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

package com.davils.kaddon.manifest

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.manifest.internal.Declared
import com.davils.kaddon.manifest.internal.isBinaryName
import com.davils.kaddon.manifest.internal.isDisplayText
import com.davils.kaddon.manifest.internal.isExportable
import com.davils.kaddon.manifest.internal.isLicense
import com.davils.kaddon.manifest.internal.isUsable
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.duplicates
import com.davils.kore.core.collection.duplicatesBy
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.collection.immutableSet
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.core.version.SemanticVersionRange
import kotlin.reflect.KProperty

/**
 * The manifest of a packaged addon: who it is, what it needs, what it offers and how it runs.
 *
 * A manifest is made with [addonManifest] or read with a [com.davils.kaddon.manifest.codec.ManifestCodec], and every
 * manifest either hands out is valid: every problem is reported at once with a code of [ViolationCodes], and the
 * texts it holds are bounded by [Limits]. Its texts come from the vendor of the addon and may be hostile; they are
 * shown only escaped.
 *
 * Immutable and thread-safe.
 *
 * @since 1.0.0
 */
public class AddonManifest internal constructor(private val declared: Declared) : Validatable {
    /**
     * The schema of the manifest, [Manifests.SCHEMA].
     *
     * @since 1.0.0
     */
    public val schema: Int get() = Manifests.SCHEMA

    /**
     * The id of the addon.
     *
     * @since 1.0.0
     */
    public val id: AddonId = declared.id

    /**
     * The version of the addon.
     *
     * @since 1.0.0
     */
    public val version: SemanticVersion = declared.version

    /**
     * The name of the addon, at most [Limits.MAX_NAME_LENGTH] characters that are shown as they are.
     *
     * @since 1.0.0
     */
    public val name: String = declared.name

    /**
     * What the addon does, at most [Limits.MAX_DESCRIPTION_LENGTH] characters that are shown as they are, or `null`.
     *
     * @since 1.0.0
     */
    public val description: String? = declared.description

    /**
     * The vendor of the addon, or `null`.
     *
     * @since 1.0.0
     */
    public val vendor: Vendor? = declared.vendor

    /**
     * The license of the addon as an SPDX license expression, such as `Apache-2.0 OR MIT`, or `null`. Only its
     * characters are checked, not its grammar.
     *
     * @since 1.0.0
     */
    public val license: String? = declared.license

    /**
     * The versions of the application that embeds Kaddon the addon works with, or `null` for every version.
     *
     * @since 1.0.0
     */
    public val host: SemanticVersionRange? = declared.host

    /**
     * The versions of the API of Kaddon the addon is built against, which must hold [ApiVersion.CURRENT] for the
     * addon to load.
     *
     * @since 1.0.0
     */
    public val api: SemanticVersionRange = declared.api

    /**
     * The binary name of the class that is the entry point of the addon, such as `com.acme.billing.BillingAddon`.
     *
     * @since 1.0.0
     */
    public val entry: String = declared.entry

    /**
     * The dependencies of the addon, in the order they were declared.
     *
     * @since 1.0.0
     */
    public val dependencies: List<ManifestDependency> = declared.dependencies.immutableList()

    /**
     * The packages the addon exports to the addons that require it.
     *
     * @since 1.0.0
     */
    public val exports: Set<String> = declared.exports.immutableSet()

    /**
     * The capabilities the addon uses, which the grant policy of the host decides on.
     *
     * @since 1.0.0
     */
    public val capabilities: Set<Capability> = declared.capabilities.immutableSet()

    /**
     * Where the addon runs.
     *
     * @since 1.0.0
     */
    public val isolation: Isolation = declared.isolation

    private val parts: List<Any?>
        get() = listOf(
            id,
            version,
            name,
            description,
            vendor,
            license,
            host,
            api,
            entry,
            dependencies,
            exports,
            capabilities,
            isolation,
        )

    override fun ValidationScope.validate() {
        text(::name, name, Limits.MAX_NAME_LENGTH)
        description?.let { found -> text(::description, found, Limits.MAX_DESCRIPTION_LENGTH) }
        val declaredVendor = vendor
        if (declaredVendor != null) within(::vendor) { with(declaredVendor) { validate() } }
        val isLicensed = license?.let(::isLicense) ?: true
        check(property = ::license, isValid = isLicensed, message = LICENSE_MESSAGE, code = LICENSE)
        val isHostUsable = host?.let(::isUsable) ?: true
        check(property = ::host, isValid = isHostUsable, message = RANGE_MESSAGE, code = ViolationCodes.INVALID_RANGE)
        check(property = ::api, isValid = isUsable(api), message = RANGE_MESSAGE, code = ViolationCodes.INVALID_RANGE)
        val isEntry = isBinaryName(entry)
        check(property = ::entry, isValid = isEntry, message = ENTRY_MESSAGE, code = ViolationCodes.INVALID_ENTRY)
        dependencies()
        exports()
        capabilities()
    }

    /**
     * Compares every part of the manifest.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same manifest.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is AddonManifest && other.parts == parts

    /**
     * Hashes every part of the manifest.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = parts.hashCode()

    /**
     * Shows the id and the version, such as `AddonManifest(com.acme.billing@1.2.0)`.
     *
     * @return the manifest as text.
     * @since 1.0.0
     */
    override fun toString(): String = "AddonManifest($id@$version)"

    private fun ValidationScope.text(property: KProperty<*>, text: String, maxLength: Int) {
        if (isDisplayText(text, maxLength)) return
        fail(property, "must be a text of at most $maxLength characters that are shown as they are", TEXT)
    }

    private fun ValidationScope.check(property: KProperty<*>, isValid: Boolean, message: String, code: ViolationCode) {
        if (isValid) return
        fail(property, message, code)
    }

    private fun ValidationScope.dependencies() {
        val declaredDependencies = declared.dependencies
        tooMany(::dependencies, declaredDependencies.size)
        val repeated = declaredDependencies.duplicatesBy { dependency -> dependency.id }
        each(::dependencies, declaredDependencies) { dependency ->
            if (dependency.id == id) fail(SELF_MESSAGE, ViolationCodes.SELF_DEPENDENCY)
            if (!isUsable(dependency.range)) fail(RANGE_MESSAGE, ViolationCodes.INVALID_RANGE)
            if (dependency.id in repeated) fail(DUPLICATE_MESSAGE, ViolationCodes.DUPLICATE_DEPENDENCY)
        }
    }

    private fun ValidationScope.exports() {
        val declaredExports = declared.exports
        tooMany(::exports, declaredExports.size)
        val repeated = declaredExports.duplicates()
        each(::exports, declaredExports) { export ->
            if (!isExportable(export)) fail(EXPORT_MESSAGE, ViolationCodes.INVALID_EXPORT)
            if (export in repeated) fail(DUPLICATE_MESSAGE, ViolationCodes.DUPLICATE_EXPORT)
        }
    }

    private fun ValidationScope.capabilities() {
        val declaredCapabilities = declared.capabilities
        tooMany(::capabilities, declaredCapabilities.size)
        val repeated = declaredCapabilities.duplicates()
        each(::capabilities, declaredCapabilities) { capability ->
            if (capability in repeated) fail(DUPLICATE_MESSAGE, ViolationCodes.DUPLICATE_CAPABILITY)
        }
    }

    private fun ValidationScope.tooMany(property: KProperty<*>, count: Int) {
        if (count <= Limits.MAX_ENTRIES) return
        fail(property, "must hold at most ${Limits.MAX_ENTRIES} entries", ViolationCodes.TOO_MANY_ENTRIES)
    }

    private companion object {
        private val TEXT: ViolationCode = ViolationCodes.INVALID_TEXT

        private val LICENSE: ViolationCode = ViolationCodes.INVALID_LICENSE

        private const val RANGE_MESSAGE: String = "must hold a version and read back from its own text"

        private const val LICENSE_MESSAGE: String = "must be an SPDX license expression of at most " +
            "${Limits.MAX_LICENSE_LENGTH} characters"

        private const val ENTRY_MESSAGE: String = "must be a binary class name of at most " +
            "${Limits.MAX_JAVA_NAME_LENGTH} characters, such as com.acme.billing.BillingAddon"

        private const val EXPORT_MESSAGE: String = "must be a package name of at most " +
            "${Limits.MAX_JAVA_NAME_LENGTH} characters outside java, javax, kotlin and kotlinx"

        private const val SELF_MESSAGE: String = "must not name the addon itself"

        private const val DUPLICATE_MESSAGE: String = "is declared more than once"
    }
}
