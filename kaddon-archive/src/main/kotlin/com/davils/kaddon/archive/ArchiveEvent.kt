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

package com.davils.kaddon.archive

import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

private const val UNREAD: String = "none"

/**
 * What an [ArchiveReader] and the verifiers of [com.davils.kaddon.archive.verification.ArchiveVerifiers] publish on the
 * event bus of the application, under [TOPIC]. An event names digests, counts, the names of verifiers and the kind of
 * a failure, never the content of an entry.
 *
 * @since 1.0.0
 */
public sealed interface ArchiveEvent : Event {
    /**
     * An archive was read within the limits and its manifest decoded.
     *
     * @property digest the digest of the archive.
     * @property entries the number of its entries, directories left out.
     * @since 1.0.0
     */
    public class Read internal constructor(public val digest: ArchiveDigest, public val entries: Int) : ArchiveEvent {
        /**
         * Compares the digest and the entries.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Read && other.digest == digest && other.entries == entries

        /**
         * Hashes the digest and the entries.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(digest, entries).hashCode()

        /**
         * Shows the digest and the entries.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Read(digest=$digest, entries=$entries)"
    }

    /**
     * An archive was refused while it was read.
     *
     * @property digest the digest of the archive, or `null` if its bytes were never read or too many.
     * @property failure why.
     * @since 1.0.0
     */
    public class Refused internal constructor(
        public val digest: ArchiveDigest?,
        public val failure: ArchiveFailure,
    ) : ArchiveEvent {
        /**
         * Compares the digest and the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Refused && other.digest == digest && other.failure == failure

        /**
         * Hashes the digest and the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(digest, failure).hashCode()

        /**
         * Shows the digest and the failure.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Refused(digest=${digest ?: UNREAD}, failure=$failure)"
    }

    /**
     * A verifier accepted an archive.
     *
     * @property digest the digest of the archive.
     * @property verifier the name of the verifier, such as `signed`.
     * @property signers the number of its signers.
     * @property isVerified `false` if verification was disabled.
     * @since 1.0.0
     */
    public class Verified internal constructor(
        public val digest: ArchiveDigest,
        public val verifier: String,
        public val signers: Int,
        public val isVerified: Boolean,
    ) : ArchiveEvent {
        private val values: List<Any> get() = listOf(digest, verifier, signers, isVerified)

        /**
         * Compares the digest, the verifier, the signers and the isVerified.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Verified && other.values == values

        /**
         * Hashes the digest, the verifier, the signers and the isVerified.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = values.hashCode()

        /**
         * Shows the digest, the verifier, the signers and the isVerified.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String =
            "Verified(digest=$digest, verifier=$verifier, signers=$signers, isVerified=$isVerified)"
    }

    /**
     * A verifier refused an archive.
     *
     * @property digest the digest of the archive.
     * @property failure why.
     * @since 1.0.0
     */
    public class Rejected internal constructor(
        public val digest: ArchiveDigest,
        public val failure: VerificationFailure,
    ) : ArchiveEvent {
        /**
         * Compares the digest and the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Rejected && other.digest == digest && other.failure == failure

        /**
         * Hashes the digest and the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(digest, failure).hashCode()

        /**
         * Shows the digest and the failure.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Rejected(digest=$digest, failure=$failure)"
    }

    /**
     * An archive was accepted by [com.davils.kaddon.archive.verification.ArchiveVerifiers.unverified] without any
     * verification. Every use publishes this event.
     *
     * @property digest the digest of the archive.
     * @property reason the reason the application gave for skipping the verification.
     * @since 1.0.0
     */
    public class VerificationDisabled internal constructor(
        public val digest: ArchiveDigest,
        public val reason: String,
    ) : ArchiveEvent {
        /**
         * Compares the digest and the reason.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same event.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is VerificationDisabled && other.digest == digest && other.reason == reason

        /**
         * Hashes the digest and the reason.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(digest, reason).hashCode()

        /**
         * Shows the digest and the reason.
         *
         * @return the event as text.
         * @since 1.0.0
         */
        override fun toString(): String = "VerificationDisabled(digest=$digest, reason=${SafeText.quoted(reason)})"
    }

    /**
     * The topic of the events of archives.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The key of the topic, `kaddon.archive`.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<ArchiveEvent> = TopicKey("kaddon.archive")
    }
}
