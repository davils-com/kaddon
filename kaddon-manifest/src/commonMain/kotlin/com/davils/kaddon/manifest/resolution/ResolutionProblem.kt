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

package com.davils.kaddon.manifest.resolution

import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.core.version.SemanticVersionRange

private const val NONE: String = "none"

/**
 * Why a [Resolver] did not select a candidate, or could not resolve at all.
 *
 * A problem shows ids, versions and ranges, never a text of a manifest.
 *
 * @since 1.0.0
 */
public sealed interface ResolutionProblem {
    /**
     * More candidates or installed addons were given than [com.davils.kaddon.manifest.Limits.MAX_CANDIDATES]; nothing
     * was resolved.
     *
     * @property count the number given.
     * @property limit the limit.
     * @since 1.0.0
     */
    public class TooMany internal constructor(public val count: Int, public val limit: Int) : ResolutionProblem {
        /**
         * Compares every property.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same problem.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is TooMany && other.count == count && other.limit == limit

        /**
         * Hashes every property.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(count, limit).hashCode()

        /**
         * Shows every property.
         *
         * @return the problem as text.
         * @since 1.0.0
         */
        override fun toString(): String = "TooMany(count=$count, limit=$limit)"
    }

    /**
     * Two candidates have the same id and a version of the same precedence, or a candidate has the id of an
     * installed addon. Every such candidate is refused, since none of them can be told apart from the other.
     *
     * @property id the addon of the refused candidate.
     * @property version the version of the refused candidate.
     * @since 1.0.0
     */
    public class Duplicate internal constructor(
        public val id: AddonId,
        public val version: SemanticVersion,
    ) : ResolutionProblem {
        /**
         * Compares every property.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same problem.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Duplicate && other.id == id && other.version == version

        /**
         * Hashes every property.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(id, version).hashCode()

        /**
         * Shows every property.
         *
         * @return the problem as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Duplicate(id=$id, version=$version)"
    }

    /**
     * The candidate names a range of the embedding application that its version does not lie in, or the
     * application has no version to check it against.
     *
     * @property id the addon of the refused candidate.
     * @property version the version of the refused candidate.
     * @property range the versions of the application the candidate works with.
     * @property host the version of the application, or `null` if it has none.
     * @since 1.0.0
     */
    public class HostIncompatible internal constructor(
        public val id: AddonId,
        public val version: SemanticVersion,
        public val range: SemanticVersionRange,
        public val host: SemanticVersion?,
    ) : ResolutionProblem {
        /**
         * Compares every property.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same problem.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is HostIncompatible &&
            other.id == id &&
            other.version == version &&
            other.range == range &&
            other.host == host

        /**
         * Hashes every property.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(id, version, range, host).hashCode()

        /**
         * Shows every property.
         *
         * @return the problem as text.
         * @since 1.0.0
         */
        override fun toString(): String {
            val shownHost = host ?: NONE
            return "HostIncompatible(id=$id, version=$version, range=$range, host=$shownHost)"
        }
    }

    /**
     * The candidate is built against a range of the API of Kaddon that the API of the host does not lie in.
     *
     * @property id the addon of the refused candidate.
     * @property version the version of the refused candidate.
     * @property range the versions of the API the candidate is built against.
     * @property api the version of the API of the host.
     * @since 1.0.0
     */
    public class ApiIncompatible internal constructor(
        public val id: AddonId,
        public val version: SemanticVersion,
        public val range: SemanticVersionRange,
        public val api: SemanticVersion,
    ) : ResolutionProblem {
        /**
         * Compares every property.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same problem.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is ApiIncompatible &&
            other.id == id &&
            other.version == version &&
            other.range == range &&
            other.api == api

        /**
         * Hashes every property.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(id, version, range, api).hashCode()

        /**
         * Shows every property.
         *
         * @return the problem as text.
         * @since 1.0.0
         */
        override fun toString(): String = "ApiIncompatible(id=$id, version=$version, range=$range, api=$api)"
    }

    /**
     * The candidate requires an addon that is neither installed nor among the candidates.
     *
     * @property id the addon of the refused candidate.
     * @property version the version of the refused candidate.
     * @property dependency the addon required.
     * @property range the versions of it the candidate works with.
     * @since 1.0.0
     */
    public class Missing internal constructor(
        public val id: AddonId,
        public val version: SemanticVersion,
        public val dependency: AddonId,
        public val range: SemanticVersionRange,
    ) : ResolutionProblem {
        /**
         * Compares every property.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same problem.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Missing &&
            other.id == id &&
            other.version == version &&
            other.dependency == dependency &&
            other.range == range

        /**
         * Hashes every property.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(id, version, dependency, range).hashCode()

        /**
         * Shows every property.
         *
         * @return the problem as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Missing(id=$id, version=$version, dependency=$dependency, range=$range)"
    }

    /**
     * The candidate depends on an addon that is installed or selected in a version outside the range of the
     * candidate, and no version of it satisfies every range that names it.
     *
     * @property id the addon of the refused candidate.
     * @property version the version of the refused candidate.
     * @property dependency the addon depended on.
     * @property range the versions of it the candidate works with.
     * @since 1.0.0
     */
    public class Incompatible internal constructor(
        public val id: AddonId,
        public val version: SemanticVersion,
        public val dependency: AddonId,
        public val range: SemanticVersionRange,
    ) : ResolutionProblem {
        /**
         * Compares every property.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same problem.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Incompatible &&
            other.id == id &&
            other.version == version &&
            other.dependency == dependency &&
            other.range == range

        /**
         * Hashes every property.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(id, version, dependency, range).hashCode()

        /**
         * Shows every property.
         *
         * @return the problem as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Incompatible(id=$id, version=$version, dependency=$dependency, range=$range)"
    }

    /**
     * The candidate requires an addon whose every candidate was refused.
     *
     * @property id the addon of the refused candidate.
     * @property version the version of the refused candidate.
     * @property dependency the addon required.
     * @since 1.0.0
     */
    public class DependencyFailed internal constructor(
        public val id: AddonId,
        public val version: SemanticVersion,
        public val dependency: AddonId,
    ) : ResolutionProblem {
        /**
         * Compares every property.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same problem.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is DependencyFailed && other.id == id && other.version == version && other.dependency == dependency

        /**
         * Hashes every property.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(id, version, dependency).hashCode()

        /**
         * Shows every property.
         *
         * @return the problem as text.
         * @since 1.0.0
         */
        override fun toString(): String = "DependencyFailed(id=$id, version=$version, dependency=$dependency)"
    }

    /**
     * The candidate requires addons that require it in turn, through the versions selected.
     *
     * @property id the addon of the refused candidate.
     * @property version the version of the refused candidate.
     * @property cycle the addons of the cycle, sorted by id.
     * @since 1.0.0
     */
    public class Cycle internal constructor(
        public val id: AddonId,
        public val version: SemanticVersion,
        public val cycle: List<AddonId>,
    ) : ResolutionProblem {
        /**
         * Compares every property.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same problem.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Cycle && other.id == id && other.version == version && other.cycle == cycle

        /**
         * Hashes every property.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(id, version, cycle).hashCode()

        /**
         * Shows every property.
         *
         * @return the problem as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Cycle(id=$id, version=$version, cycle=$cycle)"
    }
}
