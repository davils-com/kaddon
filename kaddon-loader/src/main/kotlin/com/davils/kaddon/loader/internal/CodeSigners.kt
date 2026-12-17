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

package com.davils.kaddon.loader.internal

import com.davils.kaddon.archive.verification.SignerIdentity
import java.io.ByteArrayInputStream
import java.security.CodeSigner
import java.security.cert.Certificate
import java.security.cert.CertificateFactory

private const val X509: String = "X.509"

internal fun codeSignersOf(signers: List<SignerIdentity>): List<CodeSigner> {
    val factory = CertificateFactory.getInstance(X509)
    return signers.map { signer ->
        val certificates = signer.path.map { certificate -> certificateOf(factory, certificate.encoded.toByteArray()) }
        CodeSigner(factory.generateCertPath(certificates), null)
    }
}

private fun certificateOf(factory: CertificateFactory, encoded: ByteArray): Certificate =
    factory.generateCertificate(ByteArrayInputStream(encoded))
