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
import com.davils.kaddon.loader.internal.isExposedWithin
import com.davils.kaddon.loader.internal.isPackageName
import com.davils.kaddon.loader.internal.isWithin
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableSet
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

/**
 * The packages a class space takes from the class loader of the host, as [SharedPackagesBuilder] describes them: the
 * API the host offers its addons. A package is shared with every package under it, so `com.davils.kore` shares
 * `com.davils.kore.core.text` too, except a package that has a segment named `internal` below it: `com.davils.kore`
 * shares neither `com.davils.kore.core.internal` nor `com.davils.kore.core.internal.text`. The JVM does not enforce
 * the `internal` of Kotlin, so these packages hold classes that are public to the JVM but no API of the host. A class
 * space is denied them as [Route.Denied], which publishes, counts and logs the denial. Only a package that is shared by
 * its full name, such as `com.acme.api.internal`, opens an `internal` package, with the packages under it that have no
 * further segment named `internal`. A segment is compared as a whole and case-sensitively, so `internalx` and
 * `Internal` are no such segment.
 *
 * Every class of a package under a shared package, an `internal` one included, is the class of the host, never one of
 * an archive, so that the host and its addons agree on the types they exchange and no archive defines a class in a
 * package of the host. An archive that holds a class of such a package is refused.
 *
 * Reflection is not bounded by this: an addon that holds an object of a shared class can still reach its private
 * state and its class loader through reflection, as the JVM allows. A class space is not a sandbox.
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
     * Returns whether [packageName] is shared: whether it is one of the shared packages, or lies under one of them
     * without a segment named `internal` below it.
     *
     * @param packageName the name of a package, such as `kotlin.collections`.
     * @return whether it is shared; `false` for `com.davils.kaddon.core.internal` unless it is shared by its full name.
     * @since 1.0.0
     */
    public operator fun contains(packageName: String): Boolean =
        packages.any { shared -> isExposedWithin(name = packageName, prefix = shared) }

    internal fun covers(packageName: String): Boolean =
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
         * kaddon-core, Kore, and the parts of konfetti, kollect and Knot that the API of kaddon-core names. Their
         * `internal` packages stay closed, except the ones that compiled Kotlin code links against, named in full:
         * `kotlin.internal`, `kotlin.jvm.internal` and `kotlin.coroutines.jvm.internal`, which the Kotlin compiler and
         * the inline functions of the standard library call, and `kotlinx.coroutines.internal` and
         * `kotlinx.coroutines.flow.internal`, which inline functions of the coroutines call.
         *
         * @since 1.0.0
         */
        public val DEFAULTS: Set<String> = setOf(
            "kotlin",
            "kotlin.internal",
            "kotlin.jvm.internal",
            "kotlin.coroutines.jvm.internal",
            "kotlinx.coroutines",
            "kotlinx.coroutines.internal",
            "kotlinx.coroutines.flow.internal",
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
