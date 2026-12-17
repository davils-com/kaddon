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

import com.davils.kaddon.loader.space.ClassSpace

/**
 * Where a [VisibilityPolicy] sends the name of a class or a resource that a class space is asked for.
 *
 * @since 1.0.0
 */
public sealed interface Route {
    /**
     * The JDK serves it, through the platform class loader, from a package a module of the JDK exports to everyone and
     * the policy does not deny.
     *
     * @since 1.0.0
     */
    public object Platform : Route {
        /**
         * Shows the route.
         *
         * @return `Platform`.
         * @since 1.0.0
         */
        override fun toString(): String = "Platform"
    }

    /**
     * The class loader of the host serves it, from a package the host shares.
     *
     * @since 1.0.0
     */
    public object Host : Route {
        /**
         * Shows the route.
         *
         * @return `Host`.
         * @since 1.0.0
         */
        override fun toString(): String = "Host"
    }

    /**
     * A dependency of the addon serves it from its own class space, from a package the dependency exports.
     *
     * @property space the class space of the dependency.
     * @since 1.0.0
     */
    public class Dependency internal constructor(public val space: ClassSpace) : Route {
        /**
         * Compares the class space.
         *
         * @param other the object to compare with.
         * @return whether [other] routes to the same class space.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Dependency && other.space === space

        /**
         * Hashes the class space.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = System.identityHashCode(space)

        /**
         * Shows the addon of the class space.
         *
         * @return the route as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Dependency(addon=${space.addon})"
    }

    /**
     * The class space serves it from the entries of its own archive.
     *
     * @since 1.0.0
     */
    public object Own : Route {
        /**
         * Shows the route.
         *
         * @return `Own`.
         * @since 1.0.0
         */
        override fun toString(): String = "Own"
    }

    /**
     * Nobody serves it: the class space fails with a `ClassNotFoundException` and reports the denial, or finds no
     * resource.
     *
     * @since 1.0.0
     */
    public object Denied : Route {
        /**
         * Shows the route.
         *
         * @return `Denied`.
         * @since 1.0.0
         */
        override fun toString(): String = "Denied"
    }
}
