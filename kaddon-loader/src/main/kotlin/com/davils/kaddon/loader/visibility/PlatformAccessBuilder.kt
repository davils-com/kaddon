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
 * Describes the [PlatformAccess] of a loader: [PlatformAccess.DEFAULT_PACKAGES] and
 * [PlatformAccess.DEFAULT_MODULES] unless [hasDefaults] is turned off, and every package and module [deny] and
 * [denyModule] name.
 *
 * Every name must be a name of Java identifiers of at most [Limits.MAX_NAME_LENGTH] characters, and at most
 * [Limits.MAX_PACKAGES] packages and [Limits.MAX_MODULES] modules are denied; a name outside is reported with
 * [com.davils.kaddon.loader.ViolationCodes.INVALID_NAME].
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class PlatformAccessBuilder internal constructor() : ValidatingBuilder<PlatformAccess>() {
    private val packages: MutableSet<String> = linkedSetOf()
    private val modules: MutableSet<String> = linkedSetOf()

    override val subject: String get() = "platform"

    /**
     * Whether the defaults are denied too; `true` by default. Turned off, an addon sees `sun.misc.Unsafe` again.
     *
     * @since 1.0.0
     */
    public var hasDefaults: Boolean = true
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Denies the package [name] of the JDK and every package under it, such as `java.net` for an addon that has no
     * business with the network.
     *
     * @param name the name of the package.
     * @since 1.0.0
     */
    public fun deny(name: String) {
        checkOpen()
        if (packages.size > Limits.MAX_PACKAGES) return
        packages += name
    }

    /**
     * Denies every package of the module [name] of the JDK, such as `java.desktop`.
     *
     * @param name the name of the module.
     * @since 1.0.0
     */
    public fun denyModule(name: String) {
        checkOpen()
        if (modules.size > Limits.MAX_MODULES) return
        modules += name
    }

    override fun assemble(): PlatformAccess {
        val packageDefaults = PlatformAccess.DEFAULT_PACKAGES.takeIf { hasDefaults }.orEmpty()
        val moduleDefaults = PlatformAccess.DEFAULT_MODULES.takeIf { hasDefaults }.orEmpty()
        return PlatformAccess(packages = packageDefaults + packages, modules = moduleDefaults + modules)
    }
}
