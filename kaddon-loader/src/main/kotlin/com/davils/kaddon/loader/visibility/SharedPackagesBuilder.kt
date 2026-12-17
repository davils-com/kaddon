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

package com.davils.kaddon.loader.visibility

import com.davils.kaddon.loader.Limits
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder

/**
 * Describes the [SharedPackages] of a loader: [SharedPackages.DEFAULTS] unless [hasDefaults] is turned off, and
 * every package [share] names, such as the API packages of the application.
 *
 * Every name must be a package name of Java identifiers of at most [Limits.MAX_NAME_LENGTH] characters, and at most
 * [Limits.MAX_PACKAGES] packages are shared; a name outside is reported with
 * [com.davils.kaddon.loader.ViolationCodes.INVALID_NAME].
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class SharedPackagesBuilder internal constructor() : ValidatingBuilder<SharedPackages>() {
    private val packages: MutableSet<String> = linkedSetOf()

    override val subject: String get() = "shared packages"

    /**
     * Whether [SharedPackages.DEFAULTS] are shared too; `true` by default. Turned off, not even the Kotlin standard
     * library is shared, and an addon sees only what [share] names.
     *
     * @since 1.0.0
     */
    public var hasDefaults: Boolean = true
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Shares the package [name] and every package under it that has no segment named `internal` below [name]. An
     * `internal` package is shared only by its full name, such as `com.acme.api.internal`.
     *
     * @param name the name of the package, such as `com.acme.api`.
     * @since 1.0.0
     */
    public fun share(name: String) {
        checkOpen()
        if (packages.size > Limits.MAX_PACKAGES) return
        packages += name
    }

    override fun assemble(): SharedPackages {
        val defaults = SharedPackages.DEFAULTS.takeIf { hasDefaults }.orEmpty()
        return SharedPackages(defaults + packages)
    }
}
