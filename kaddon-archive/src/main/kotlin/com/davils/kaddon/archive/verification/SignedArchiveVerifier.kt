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

import com.davils.kaddon.archive.Archive
import com.davils.kaddon.archive.internal.SignedVerification
import com.davils.kore.core.outcome.Outcome
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.x509.path.RevocationChecker
import kotlin.time.Clock

/**
 * Accepts an archive in the signed JAR format whose every entry is signed by the same signers, each of whom leads to
 * a trust anchor of the application.
 *
 * The verification fails closed, in this order:
 *
 * 1. The signature files (`META-INF/<name>.SF`) and signature blocks (`META-INF/<name>.RSA`, `.DSA` or `.EC`) are
 *    paired by name; an archive without them is [VerificationFailure.Unsigned], more than
 *    [com.davils.kaddon.archive.Limits.MAX_SIGNERS] pairs are refused, and a file without its block is
 *    [VerificationFailure.Malformed].
 * 2. krypt verifies the CMS signature of every block over its signature file under the policy of [crypto], so a weak
 *    algorithm, a signature that does not verify or a changed signature file is refused, whatever the JDK accepts.
 * 3. A `JarInputStream` that verifies reads every entry of [Archive.bytes]; a digest that no longer matches is
 *    [VerificationFailure.Tampered]. The entries it sees must be exactly the entries of the archive.
 * 4. Every entry a signature file names must be in the archive, so an archive cut short or with an entry removed
 *    is refused, which the JDK alone would accept.
 * 5. Every entry but `META-INF/MANIFEST.MF` and the signature files must carry signers, so an entry added after
 *    signing, an entry before the manifest, which the JDK never verifies, and an unsigned file in `META-INF` are
 *    refused; and every entry must carry the same signers, those of the blocks.
 * 6. The certificate of every signer must lead to an anchor of [anchors] at the time of [clock], allow code signing
 *    and, with a [revocation] checker, be known not to be revoked; a time-stamp of the signature is not honoured, so
 *    an archive whose signer expired is refused.
 *
 * Every failure is typed. The [anchors], the [revocation] checker and the [clock] are contained: an exception of the
 * anchors or the clock fails the verification with [VerificationFailure.Faulted], and one of the checker counts as
 * an unknown status.
 * Thread-safe: the verifier keeps no state between verifications.
 *
 * @param anchors the trust anchors, asked for at every verification.
 * @param revocation the revocation checker, or `null` to check no revocation; with a checker an unknown status fails
 *   the verification.
 * @param crypto the crypto of krypt whose policy decides which algorithms and keys are accepted.
 * @param clock the clock the certificates must be valid at; the clock of the environment of [crypto] by default.
 * @constructor Verifies against [anchors].
 * @since 1.0.0
 */
public class SignedArchiveVerifier(
    anchors: TrustAnchors,
    private val revocation: RevocationChecker?,
    crypto: Crypto = Crypto(),
    clock: Clock = crypto.environment.clock,
) : ArchiveVerifier {
    private val verification: SignedVerification = SignedVerification(
        anchors = anchors,
        revocation = revocation,
        crypto = crypto,
        clock = clock,
    )

    /**
     * Verifies the signatures of [archive].
     *
     * @param archive the archive.
     * @return a verification named `signed` with every signer, or why the archive was refused.
     * @since 1.0.0
     */
    override suspend fun verify(archive: Archive): Outcome<Verification, VerificationFailure> =
        verification.verify(archive)

    /**
     * Shows whether revocation is checked.
     *
     * @return the verifier as text.
     * @since 1.0.0
     */
    override fun toString(): String = "SignedArchiveVerifier(revocation=${revocation != null})"
}
