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

package com.davils.kaddon.archive.fixture

import com.davils.kaddon.archive.verification.SignedArchiveVerifier
import com.davils.kaddon.archive.verification.TrustAnchors
import com.davils.kaddon.testing.TestArchives
import com.davils.krypt.cms.Cms
import com.davils.krypt.core.algorithm.KeyType
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.primitive.signature.Signer
import com.davils.krypt.x509.Certificate
import com.davils.krypt.x509.Certificates
import com.davils.krypt.x509.path.RevocationChecker
import com.davils.krypt.x509.path.RevocationStatus
import com.davils.krypt.x509.path.TrustAnchor
import kotlinx.io.bytestring.ByteString
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlin.time.Duration.Companion.days

internal const val TRUSTED_SIGNATURE: String = "META-INF/TRUSTED.SF"
internal const val TRUSTED_BLOCK: String = "META-INF/TRUSTED.EC"

internal fun anchorsOf(vararg certificates: Certificate): TrustAnchors =
    TrustAnchors.of(certificates.map(TrustAnchor::of))

internal fun revocationOf(status: RevocationStatus): RevocationChecker = RevocationChecker { _, _, _, _ -> status }

internal fun verifierOf(
    archives: TestArchives,
    status: RevocationStatus = RevocationStatus.Good,
    crypto: Crypto = Crypto(),
): SignedArchiveVerifier =
    SignedArchiveVerifier(anchors = anchorsOf(archives.anchor), revocation = revocationOf(status), crypto = crypto)

internal fun strangerOf(archives: TestArchives): Certificate = archives.untrusted.chain.last()

internal fun entryOf(archive: ByteString, name: String): ByteString {
    ZipInputStream(ByteArrayInputStream(archive.toByteArray())).use { zip ->
        val _ = generateSequence { zip.nextEntry }.first { entry -> entry.name == name }
        return ByteString(zip.readAllBytes())
    }
}

internal suspend fun blockOf(content: ByteString, signers: Int): ByteString {
    val crypto = Crypto()
    val keys = (1..signers).map { index -> selfSignedOf(crypto, "signer $index") }
    val signed = Cms(crypto).sign(content) {
        isDetached = true
        keys.forEach { (key, certificate) -> signer(key, certificate) }
    }
    return signed.encoded
}

private suspend fun selfSignedOf(crypto: Crypto, name: String): Pair<Signer, Certificate> {
    val pair = crypto.keys.generate(KeyType.P256)
    val signer = crypto.signatures.signer(pair.privateKey)
    val now = crypto.environment.clock.now()
    val certificate = Certificates(crypto).issue(signer) {
        subject { commonName("kaddon archive test $name") }
        publicKey = pair.publicKey
        notBefore = now - 1.days
        notAfter = now + 1.days
    }
    return signer to certificate
}
