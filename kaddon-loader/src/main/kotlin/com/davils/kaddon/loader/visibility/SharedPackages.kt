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
 * The packages a class space takes from the class loader of the host, as [SharedPackagesBuilder] describes them: the
 * API the host offers its addons. A package is shared with every package under it, so `com.davils.kore` shares
 * `com.davils.kore.core.text` too.
 *
 * Every class of a shared package is the class of the host, never one of an archive, so that the host and its addons
 * agree on the types they exchange. An archive that holds a class of a shared package is refused.
 *
 * Immutable and thread-safe.
 *
 * @since 1.0.0
 */
public class SharedPackages internal constructor(packages: Set<String>) : Validatable {
    /**
     * The shared packages.
     *
     * @since 1.0.0
     */
    public val packages: Set<String> = packages.immutableSet()

    /**
     * Returns whether [packageName] lies under one of the shared packages.
     *
     * @param packageName the name of a package, such as `kotlin.collections`.
     * @return whether it is shared.
     * @since 1.0.0
     */
    public operator fun contains(packageName: String): Boolean =
        packages.any { shared -> isWithin(name = packageName, prefix = shared) }

    override fun ValidationScope.validate() {
        if (packages.size > Limits.MAX_PACKAGES) {
            fail(::packages, "must be at most ${Limits.MAX_PACKAGES}", ViolationCodes.TOO_MANY_NAMES)
        }
        val invalid = packages.filterNot(::isPackageName)
        each(::packages, invalid) { _ -> fail(INVALID, ViolationCodes.INVALID_NAME) }
    }

    /**
     * Compares the packages.
     *
     * @param other the object to compare with.
     * @return whether [other] shares the same packages.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is SharedPackages && other.packages == packages

    /**
     * Hashes the packages.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = packages.hashCode()

    /**
     * Shows the number of packages.
     *
     * @return the packages as text.
     * @since 1.0.0
     */
    override fun toString(): String = "SharedPackages(packages=${packages.size})"

    /**
     * The packages every host shares unless its loader says otherwise.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val INVALID: String = "must be a package name of Java identifiers"

        /**
         * The packages a [SharedPackagesBuilder] starts from: the Kotlin standard library, the coroutines, the API of
         * kaddon-core, Kore, and the parts of konfetti, kollect and Knot that the API of kaddon-core names.
         *
         * @since 1.0.0
         */
        public val DEFAULTS: Set<String> = setOf(
            "kotlin",
            "kotlinx.coroutines",
            "com.davils.kaddon.core",
            "com.davils.kore",
            "com.davils.konfetti.core",
            "com.davils.kollect.core",
            "com.davils.knot.shutdown",
            "com.davils.knot.failure",
        ).immutableSet()

        /**
         * The packages of a [SharedPackagesBuilder] that changes nothing, [DEFAULTS].
         *
         * @since 1.0.0
         */
        public val DEFAULT: SharedPackages = SharedPackages(DEFAULTS)
    }
}
