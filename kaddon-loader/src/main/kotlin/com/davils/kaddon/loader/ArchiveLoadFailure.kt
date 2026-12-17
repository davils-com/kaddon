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

package com.davils.kaddon.loader

import com.davils.kaddon.archive.ArchiveFailure
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.core.LoadFailure
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.loader.internal.nameOf
import com.davils.kaddon.manifest.ApiVersion
import com.davils.kaddon.manifest.Isolation
import com.davils.kore.core.version.SemanticVersionRange
import kotlin.reflect.KClass

/**
 * Why [ArchiveLoader.load] did not load an archive. A failure names ids, versions, the kind of a problem and the class
 * of a cause, never the content of an entry or the message of an exception; a name that comes from the archive is held
 * quoted and escaped by `SafeText` of Kore.
 *
 * @since 1.0.0
 */
public sealed interface ArchiveLoadFailure {
    /**
     * The archive was refused while it was read.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class NotRead internal constructor(public val failure: ArchiveFailure) : ArchiveLoadFailure {
        /**
         * Compares the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is NotRead && other.failure == failure

        /**
         * Hashes the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = failure.hashCode()

        /**
         * Shows the failure.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "NotRead(failure=$failure)"
    }

    /**
     * The verifier of the loader refused the archive.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class NotVerified internal constructor(public val failure: VerificationFailure) : ArchiveLoadFailure {
        /**
         * Compares the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is NotVerified && other.failure == failure

        /**
         * Hashes the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = failure.hashCode()

        /**
         * Shows the failure.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "NotVerified(failure=$failure)"
    }

    /**
     * The manifest asks for [Isolation.Process] and the loader gives [Isolation.InProcess]; such an addon runs in a
     * process of its own, never in a class space of the host.
     *
     * @since 1.0.0
     */
    public object RequiresProcess : ArchiveLoadFailure {
        /**
         * Shows the failure.
         *
         * @return `RequiresProcess`.
         * @since 1.0.0
         */
        override fun toString(): String = "RequiresProcess"
    }

    /**
     * The addon is built against versions of the API of Kaddon that do not hold [ApiVersion.CURRENT].
     *
     * @property api the versions the manifest names.
     * @since 1.0.0
     */
    public class IncompatibleApi internal constructor(public val api: SemanticVersionRange) : ArchiveLoadFailure {
        /**
         * Compares the api.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is IncompatibleApi && other.api == api

        /**
         * Hashes the api.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = api.hashCode()

        /**
         * Shows the api.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "IncompatibleApi(api=$api)"
    }

    /**
     * The addon works with versions of the application that do not hold the version of the host.
     *
     * @property host the versions the manifest names.
     * @since 1.0.0
     */
    public class IncompatibleHost internal constructor(public val host: SemanticVersionRange) : ArchiveLoadFailure {
        /**
         * Compares the host.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is IncompatibleHost && other.host == host

        /**
         * Hashes the host.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = host.hashCode()

        /**
         * Shows the host.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "IncompatibleHost(host=$host)"
    }

    /**
     * The loader holds an addon with the same id already.
     *
     * @property addon the id.
     * @since 1.0.0
     */
    public class Duplicate internal constructor(public val addon: AddonId) : ArchiveLoadFailure {
        /**
         * Compares the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Duplicate && other.addon == addon

        /**
         * Hashes the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = addon.hashCode()

        /**
         * Shows the addon.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Duplicate(addon=$addon)"
    }

    /**
     * Another load of an addon with the same id runs at the same time.
     *
     * @property addon the id.
     * @since 1.0.0
     */
    public class Busy internal constructor(public val addon: AddonId) : ArchiveLoadFailure {
        /**
         * Compares the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Busy && other.addon == addon

        /**
         * Hashes the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = addon.hashCode()

        /**
         * Shows the addon.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Busy(addon=$addon)"
    }

    /**
     * The addon requires an addon that this loader did not load or that does not run.
     *
     * @property addon the addon.
     * @property dependency the addon it requires.
     * @since 1.0.0
     */
    public class MissingDependency internal constructor(
        public val addon: AddonId,
        public val dependency: AddonId,
    ) : ArchiveLoadFailure {
        /**
         * Compares the addon and the dependency.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is MissingDependency && other.addon == addon && other.dependency == dependency

        /**
         * Hashes the addon and the dependency.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, dependency).hashCode()

        /**
         * Shows the addon and the dependency.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "MissingDependency(addon=$addon, dependency=$dependency)"
    }

    /**
     * The addon requires an addon in versions that do not hold the version this loader loaded.
     *
     * @property addon the addon.
     * @property dependency the addon it requires.
     * @since 1.0.0
     */
    public class IncompatibleDependency internal constructor(
        public val addon: AddonId,
        public val dependency: AddonId,
    ) : ArchiveLoadFailure {
        /**
         * Compares the addon and the dependency.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is IncompatibleDependency && other.addon == addon && other.dependency == dependency

        /**
         * Hashes the addon and the dependency.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, dependency).hashCode()

        /**
         * Shows the addon and the dependency.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "IncompatibleDependency(addon=$addon, dependency=$dependency)"
    }

    /**
     * The archive holds a `META-INF/MANIFEST.MF` that the JDK cannot read.
     *
     * @since 1.0.0
     */
    public object MalformedJarManifest : ArchiveLoadFailure {
        /**
         * Shows the failure.
         *
         * @return `MalformedJarManifest`.
         * @since 1.0.0
         */
        override fun toString(): String = "MalformedJarManifest"
    }

    /**
     * The archive holds classes of a package its class space may not define.
     *
     * @property packageName the name of the package, quoted, escaped and shortened to [Limits.MAX_SHOWN_NAME_LENGTH] by
     *   `SafeText` of Kore.
     * @property conflict why the package is not the addon's.
     * @since 1.0.0
     */
    public class Conflict internal constructor(
        public val packageName: String,
        public val conflict: PackageConflict,
    ) : ArchiveLoadFailure {
        /**
         * Compares the packageName and the conflict.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Conflict && other.packageName == packageName && other.conflict == conflict

        /**
         * Hashes the packageName and the conflict.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(packageName, conflict).hashCode()

        /**
         * Shows the packageName and the conflict.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Conflict(packageName=$packageName, conflict=$conflict)"
    }

    /**
     * The JDK cannot read a certificate of a signer the verifier accepted, so the code source of the class space
     * cannot name it.
     *
     * @since 1.0.0
     */
    public object UnreadableSigners : ArchiveLoadFailure {
        /**
         * Shows the failure.
         *
         * @return `UnreadableSigners`.
         * @since 1.0.0
         */
        override fun toString(): String = "UnreadableSigners"
    }

    /**
     * The entry point the manifest names cannot start an addon.
     *
     * @property problem why.
     * @since 1.0.0
     */
    public class InvalidEntry internal constructor(public val problem: EntryProblem) : ArchiveLoadFailure {
        /**
         * Compares the problem.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is InvalidEntry && other.problem == problem

        /**
         * Hashes the problem.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = problem.hashCode()

        /**
         * Shows the problem.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "InvalidEntry(problem=$problem)"
    }

    /**
     * The entry point threw while it was loaded, created or asked for its addon.
     *
     * @property cause the class of what it threw; its message is never kept.
     * @since 1.0.0
     */
    public class EntryFailed internal constructor(public val cause: KClass<out Throwable>) : ArchiveLoadFailure {
        /**
         * Compares the cause.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is EntryFailed && other.cause == cause

        /**
         * Hashes the cause.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = cause.hashCode()

        /**
         * Shows the cause.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "EntryFailed(cause=${nameOf(cause)})"
    }

    /**
     * The entry point returned an addon whose id is not the id of the manifest.
     *
     * @property expected the id of the manifest.
     * @property actual the id of the addon.
     * @since 1.0.0
     */
    public class WrongAddon internal constructor(
        public val expected: AddonId,
        public val actual: AddonId,
    ) : ArchiveLoadFailure {
        /**
         * Compares the expected and the actual.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is WrongAddon && other.expected == expected && other.actual == actual

        /**
         * Hashes the expected and the actual.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(expected, actual).hashCode()

        /**
         * Shows the expected and the actual.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "WrongAddon(expected=$expected, actual=$actual)"
    }

    /**
     * The host refused the addon; it released its class space.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class NotLoaded internal constructor(public val failure: LoadFailure) : ArchiveLoadFailure {
        /**
         * Compares the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is NotLoaded && other.failure == failure

        /**
         * Hashes the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = failure.hashCode()

        /**
         * Shows the failure.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "NotLoaded(failure=$failure)"
    }
}
