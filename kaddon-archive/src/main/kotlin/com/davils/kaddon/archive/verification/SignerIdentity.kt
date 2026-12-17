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

package com.davils.kaddon.archive.verification

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.krypt.asn1.DerInteger
import com.davils.krypt.core.encoding.Hex
import com.davils.krypt.x509.Certificate
import com.davils.krypt.x509.name.DistinguishedName
import com.davils.krypt.x509.path.TrustAnchor
import kotlinx.io.bytestring.ByteString

/**
 * A signer of an archive whose certificate leads to a trust anchor of the application.
 *
 * Immutable and thread-safe.
 *
 * @property subject the subject of the certificate of the signer.
 * @property issuer the issuer of the certificate of the signer.
 * @property serial the serial number of the certificate of the signer.
 * @property fingerprint the SHA-256 digest of the encoding of the certificate of the signer.
 * @property anchor the trust anchor the path leads to.
 * @since 1.0.0
 */
public class SignerIdentity internal constructor(
    public val subject: DistinguishedName,
    public val issuer: DistinguishedName,
    public val serial: DerInteger,
    public val fingerprint: ByteString,
    path: List<Certificate>,
    public val anchor: TrustAnchor,
) {
    /**
     * The validated path, the certificate of the signer first and the anchor left out, such as for the code signers
     * of a class space.
     *
     * @since 1.0.0
     */
    public val path: List<Certificate> = path.immutableList()

    /**
     * Compares the fingerprint and the anchor.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same signer.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is SignerIdentity && other.fingerprint == fingerprint && other.anchor == anchor

    /**
     * Hashes the fingerprint and the anchor.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(fingerprint, anchor).hashCode()

    /**
     * Shows the subject, the issuer, the serial number and the fingerprint, each escaped where it comes from a
     * certificate.
     *
     * @return the signer as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "SignerIdentity(subject=$subject, issuer=$issuer, serial=$serial, fingerprint=${Hex.encode(fingerprint)})"
}
