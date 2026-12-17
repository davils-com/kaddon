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

package com.davils.kaddon.archive

import com.davils.kaddon.archive.internal.nameOf
import com.davils.kaddon.manifest.codec.ManifestFailure
import kotlin.reflect.KClass

private const val WHOLE: String = "none"

/**
 * Why [ArchiveReader.read] refused an archive. A failure names the kind of the problem, the limit it broke and the
 * entry it concerns, never the content of an entry; the name of an entry comes from the archive and is held quoted,
 * escaped and shortened to [Limits.MAX_SHOWN_NAME_LENGTH] by `SafeText` of Kore.
 *
 * @since 1.0.0
 */
public sealed interface ArchiveFailure {
    /**
     * The [ArchiveSource] handed out no archive.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class Unreadable internal constructor(public val failure: SourceFailure) : ArchiveFailure {
        /**
         * Compares the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Unreadable && other.failure == failure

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
        override fun toString(): String = "Unreadable(failure=$failure)"
    }

    /**
     * The [ArchiveSource] or the [com.davils.kaddon.manifest.codec.ManifestCodec], code of the application, threw.
     *
     * @property cause the class of what it threw; its message is never kept.
     * @since 1.0.0
     */
    public class Faulted internal constructor(public val cause: KClass<out Throwable>) : ArchiveFailure {
        /**
         * Compares the cause.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Faulted && other.cause == cause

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
        override fun toString(): String = "Faulted(cause=${nameOf(cause)})"
    }

    /**
     * The archive broke a limit of [ArchiveLimits]; reading stopped there, before the work grew beyond it.
     *
     * @property limit the limit.
     * @property entry the quoted name of the entry that broke it, or `null` for a limit of the whole archive.
     * @since 1.0.0
     */
    public class OverLimit internal constructor(
        public val limit: LimitKind,
        public val entry: String?,
    ) : ArchiveFailure {
        /**
         * Compares the limit and the entry.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is OverLimit && other.limit == limit && other.entry == entry

        /**
         * Hashes the limit and the entry.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(limit, entry).hashCode()

        /**
         * Shows the limit and the entry.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "OverLimit(limit=$limit, entry=${entry ?: WHOLE})"
    }

    /**
     * The bytes are no archive a `ZipInputStream` reads to its end: a broken header, a wrong size or checksum, a
     * truncated entry or a directory with content.
     *
     * @since 1.0.0
     */
    public object Malformed : ArchiveFailure {
        /**
         * Shows the failure.
         *
         * @return `Malformed`.
         * @since 1.0.0
         */
        override fun toString(): String = "Malformed"
    }

    /**
     * An entry is encrypted; Kaddon reads no encrypted entry.
     *
     * @since 1.0.0
     */
    public object Encrypted : ArchiveFailure {
        /**
         * Shows the failure.
         *
         * @return `Encrypted`.
         * @since 1.0.0
         */
        override fun toString(): String = "Encrypted"
    }

    /**
     * The name of an entry is no safe relative path.
     *
     * @property entry the quoted name.
     * @property problem what is wrong with it.
     * @since 1.0.0
     */
    public class InvalidName internal constructor(
        public val entry: String,
        public val problem: NameProblem,
    ) : ArchiveFailure {
        /**
         * Compares the entry and the problem.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is InvalidName && other.entry == entry && other.problem == problem

        /**
         * Hashes the entry and the problem.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(entry, problem).hashCode()

        /**
         * Shows the entry and the problem.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "InvalidName(entry=$entry, problem=$problem)"
    }

    /**
     * A name appears twice, such as a second `META-INF/MANIFEST.MF` or a second manifest of the addon.
     *
     * @property entry the quoted name.
     * @since 1.0.0
     */
    public class Duplicate internal constructor(public val entry: String) : ArchiveFailure {
        /**
         * Compares the entry.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Duplicate && other.entry == entry

        /**
         * Hashes the entry.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = entry.hashCode()

        /**
         * Shows the entry.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Duplicate(entry=$entry)"
    }

    /**
     * A name equals an earlier one once both are normalized to NFKC and their case is folded, such as
     * `Billing.class` and `billing.class`, which collide on a filesystem that ignores case.
     *
     * @property entry the quoted name of the later entry.
     * @since 1.0.0
     */
    public class Collision internal constructor(public val entry: String) : ArchiveFailure {
        /**
         * Compares the entry.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Collision && other.entry == entry

        /**
         * Hashes the entry.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = entry.hashCode()

        /**
         * Shows the entry.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Collision(entry=$entry)"
    }

    /**
     * An entry is an archive itself, named `.jar`, `.zip`, `.war`, `.ear` or `.jmod`; Kaddon loads no nested archive.
     *
     * @property entry the quoted name.
     * @since 1.0.0
     */
    public class Nested internal constructor(public val entry: String) : ArchiveFailure {
        /**
         * Compares the entry.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Nested && other.entry == entry

        /**
         * Hashes the entry.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = entry.hashCode()

        /**
         * Shows the entry.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Nested(entry=$entry)"
    }

    /**
     * The archive has no entry [com.davils.kaddon.manifest.Manifests.PATH].
     *
     * @since 1.0.0
     */
    public object MissingManifest : ArchiveFailure {
        /**
         * Shows the failure.
         *
         * @return `MissingManifest`.
         * @since 1.0.0
         */
        override fun toString(): String = "MissingManifest"
    }

    /**
     * The manifest of the addon was refused by the codec.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class InvalidManifest internal constructor(public val failure: ManifestFailure) : ArchiveFailure {
        /**
         * Compares the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is InvalidManifest && other.failure == failure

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
        override fun toString(): String = "InvalidManifest(failure=$failure)"
    }
}
