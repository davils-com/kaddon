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

package com.davils.kaddon.archive.verification

import com.davils.kaddon.archive.internal.nameOf
import com.davils.krypt.cms.CmsFailure
import com.davils.krypt.x509.path.PathFailure
import kotlin.reflect.KClass

/**
 * Why an [ArchiveVerifier] refused an archive. A failure names the kind of the problem and the entry it concerns,
 * never the content of an entry or the message of an exception; the name of an entry comes from the archive and is
 * held quoted, escaped and shortened to [com.davils.kaddon.archive.Limits.MAX_SHOWN_NAME_LENGTH] by `SafeText` of
 * Kore.
 *
 * @since 1.0.0
 */
public sealed interface VerificationFailure {
    /**
     * The archive carries no signature file and no signature block in `META-INF`.
     *
     * @since 1.0.0
     */
    public object Unsigned : VerificationFailure {
        /**
         * Shows the failure.
         *
         * @return `Unsigned`.
         * @since 1.0.0
         */
        override fun toString(): String = "Unsigned"
    }

    /**
     * The archive carries more than [com.davils.kaddon.archive.Limits.MAX_SIGNERS] signatures.
     *
     * @since 1.0.0
     */
    public object TooManySigners : VerificationFailure {
        /**
         * Shows the failure.
         *
         * @return `TooManySigners`.
         * @since 1.0.0
         */
        override fun toString(): String = "TooManySigners"
    }

    /**
     * A signature cannot be read: a signature file without its block or a block without its file, a block that is no
     * CMS signed data with exactly one signer, a manifest of the JAR that cannot be read, or a signer whose certificate
     * krypt cannot read.
     *
     * @since 1.0.0
     */
    public object Malformed : VerificationFailure {
        /**
         * Shows the failure.
         *
         * @return `Malformed`.
         * @since 1.0.0
         */
        override fun toString(): String = "Malformed"
    }

    /**
     * krypt refused the CMS signature of a signature file under the policy of its crypto, such as a weak algorithm, a
     * signature that does not verify or a signature file that changed.
     *
     * @property reason why.
     * @since 1.0.0
     */
    public class SignatureRefused internal constructor(public val reason: CmsFailure) : VerificationFailure {
        /**
         * Compares the reason.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is SignatureRefused && other.reason == reason

        /**
         * Hashes the reason.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = reason.hashCode()

        /**
         * Shows the reason.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "SignatureRefused(reason=$reason)"
    }

    /**
     * The JAR verification of the JDK found an entry, the manifest or its main attributes whose digest no longer
     * matches its signature.
     *
     * @since 1.0.0
     */
    public object Tampered : VerificationFailure {
        /**
         * Shows the failure.
         *
         * @return `Tampered`.
         * @since 1.0.0
         */
        override fun toString(): String = "Tampered"
    }

    /**
     * An entry was seen by the JAR verification but is not an entry of the archive, or the other way round, so the
     * verification would not cover what is loaded.
     *
     * @property entry the quoted name.
     * @since 1.0.0
     */
    public class UnknownEntry internal constructor(public val entry: String) : VerificationFailure {
        /**
         * Compares the entry.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is UnknownEntry && other.entry == entry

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
        override fun toString(): String = "UnknownEntry(entry=$entry)"
    }

    /**
     * An entry that a signature file names is missing from the archive, such as an entry cut off with the rest of the
     * archive or removed after signing, which the JAR verification of the JDK would not notice.
     *
     * @property entry the quoted name.
     * @since 1.0.0
     */
    public class MissingEntry internal constructor(public val entry: String) : VerificationFailure {
        /**
         * Compares the entry.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is MissingEntry && other.entry == entry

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
        override fun toString(): String = "MissingEntry(entry=$entry)"
    }

    /**
     * An entry carries no signer: it was added after signing, lies before `META-INF/MANIFEST.MF`, where the JAR
     * verification never sees a signature, or is no signature file in `META-INF` and was never signed.
     *
     * @property entry the quoted name of the first such entry.
     * @since 1.0.0
     */
    public class PartiallySigned internal constructor(public val entry: String) : VerificationFailure {
        /**
         * Compares the entry.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is PartiallySigned && other.entry == entry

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
        override fun toString(): String = "PartiallySigned(entry=$entry)"
    }

    /**
     * The entries are not signed by one and the same set of signers, or a signature in `META-INF` signs none of them.
     *
     * @since 1.0.0
     */
    public object MixedSigners : VerificationFailure {
        /**
         * Shows the failure.
         *
         * @return `MixedSigners`.
         * @since 1.0.0
         */
        override fun toString(): String = "MixedSigners"
    }

    /**
     * The certificate of a signer does not lead to a trust anchor at the time of the clock, for a reason other than an
     * expired or revoked certificate.
     *
     * @property reason why, as the path validation of krypt reports it.
     * @since 1.0.0
     */
    public class Untrusted internal constructor(public val reason: PathFailure) : VerificationFailure {
        /**
         * Compares the reason.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Untrusted && other.reason == reason

        /**
         * Hashes the reason.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = reason.hashCode()

        /**
         * Shows the reason.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Untrusted(reason=$reason)"
    }

    /**
     * A certificate on the path of a signer is not valid at the time of the clock.
     *
     * @since 1.0.0
     */
    public object Expired : VerificationFailure {
        /**
         * Shows the failure.
         *
         * @return `Expired`.
         * @since 1.0.0
         */
        override fun toString(): String = "Expired"
    }

    /**
     * The revocation checker reports a certificate on the path of a signer as revoked.
     *
     * @since 1.0.0
     */
    public object Revoked : VerificationFailure {
        /**
         * Shows the failure.
         *
         * @return `Revoked`.
         * @since 1.0.0
         */
        override fun toString(): String = "Revoked"
    }

    /**
     * The digest of the archive is not in the allowlist of a [DigestPinning].
     *
     * @since 1.0.0
     */
    public object NotPinned : VerificationFailure {
        /**
         * Shows the failure.
         *
         * @return `NotPinned`.
         * @since 1.0.0
         */
        override fun toString(): String = "NotPinned"
    }

    /**
     * Code of the application threw: a verifier, the [TrustAnchors], a [DigestAllowlist] or the clock of a
     * [SignedArchiveVerifier].
     *
     * @property cause the class of what it threw; its message is never kept.
     * @since 1.0.0
     */
    public class Faulted internal constructor(public val cause: KClass<out Throwable>) : VerificationFailure {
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
     * No verifier of [ArchiveVerifiers.anyOf] accepted the archive.
     *
     * @property failures the failure of every verifier, in their order.
     * @since 1.0.0
     */
    public class NoneAccepted internal constructor(
        public val failures: List<VerificationFailure>,
    ) : VerificationFailure {
        /**
         * Compares the failures.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is NoneAccepted && other.failures == failures

        /**
         * Hashes the failures.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = failures.hashCode()

        /**
         * Shows the failures.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "NoneAccepted(failures=$failures)"
    }
}
