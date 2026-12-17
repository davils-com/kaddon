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

package com.davils.kaddon.loader.visibility

import com.davils.kaddon.loader.Limits
import com.davils.kaddon.loader.ViolationCodes
import com.davils.kaddon.loader.internal.isPackageName
import com.davils.kaddon.loader.internal.isWithin
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableSet
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

/**
 * What a class space may take from the JDK, as [PlatformAccessBuilder] describes it. A class space sees a package of
 * a module of the JDK only if the module exports it to everyone, and only if neither the package, nor a package above
 * it, nor its module is denied here; a package the JDK keeps to itself, such as `jdk.internal.misc` or `sun.nio.ch`,
 * is never seen.
 *
 * Immutable and thread-safe.
 *
 * @since 1.0.0
 */
public class PlatformAccess internal constructor(packages: Set<String>, modules: Set<String>) : Validatable {
    /**
     * The denied packages; each is denied with every package under it.
     *
     * @since 1.0.0
     */
    public val deniedPackages: Set<String> = packages.immutableSet()

    /**
     * The denied modules of the JDK, such as `jdk.unsupported`.
     *
     * @since 1.0.0
     */
    public val deniedModules: Set<String> = modules.immutableSet()

    /**
     * Returns whether the package [packageName] of the module [moduleName] is denied.
     *
     * @param packageName the name of the package, such as `sun.misc`.
     * @param moduleName the name of its module, such as `jdk.unsupported`.
     * @return whether it is denied.
     * @since 1.0.0
     */
    public fun isDenied(packageName: String, moduleName: String): Boolean {
        if (moduleName in deniedModules) return true
        return deniedPackages.any { denied -> isWithin(name = packageName, prefix = denied) }
    }

    override fun ValidationScope.validate() {
        if (deniedPackages.size > Limits.MAX_PACKAGES) {
            fail(::deniedPackages, "must be at most ${Limits.MAX_PACKAGES}", ViolationCodes.TOO_MANY_NAMES)
        }
        if (deniedModules.size > Limits.MAX_MODULES) {
            fail(::deniedModules, "must be at most ${Limits.MAX_MODULES}", ViolationCodes.TOO_MANY_NAMES)
        }
        val packages = deniedPackages.filterNot(::isPackageName)
        each(::deniedPackages, packages) { _ -> fail(INVALID, ViolationCodes.INVALID_NAME) }
        val modules = deniedModules.filterNot(::isPackageName)
        each(::deniedModules, modules) { _ -> fail(INVALID, ViolationCodes.INVALID_NAME) }
    }

    /**
     * Compares the denied packages and modules.
     *
     * @param other the object to compare with.
     * @return whether [other] denies the same.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is PlatformAccess && other.deniedPackages == deniedPackages && other.deniedModules == deniedModules

    /**
     * Hashes the denied packages and modules.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(deniedPackages, deniedModules).hashCode()

    /**
     * Shows the number of denied packages and modules.
     *
     * @return the access as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "PlatformAccess(deniedPackages=${deniedPackages.size}, deniedModules=${deniedModules.size})"

    /**
     * What every loader denies unless it says otherwise.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val INVALID: String = "must be a name of Java identifiers"

        /**
         * The packages a [PlatformAccessBuilder] denies from the start: `jdk.internal`, `sun.misc` and `sun.reflect`.
         *
         * @since 1.0.0
         */
        public val DEFAULT_PACKAGES: Set<String> = setOf("jdk.internal", "sun.misc", "sun.reflect").immutableSet()

        /**
         * The modules a [PlatformAccessBuilder] denies from the start: `jdk.unsupported`.
         *
         * @since 1.0.0
         */
        public val DEFAULT_MODULES: Set<String> = setOf("jdk.unsupported").immutableSet()

        /**
         * The access of a [PlatformAccessBuilder] that changes nothing.
         *
         * @since 1.0.0
         */
        public val DEFAULT: PlatformAccess = PlatformAccess(packages = DEFAULT_PACKAGES, modules = DEFAULT_MODULES)
    }
}
