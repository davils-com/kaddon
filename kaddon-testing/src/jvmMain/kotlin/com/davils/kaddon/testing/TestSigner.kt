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

package com.davils.kaddon.testing

import com.davils.krypt.x509.Certificate

/**
 * A signer of the archives of [TestArchives]: a P-256 key and its certificate chain, the certificate first and the
 * root of its authority last.
 *
 * Its key exists only in memory for the life of the [TestArchives] that made it; it is not fit for anything but tests.
 *
 * @property name the name of the signature files the signer writes into an archive, such as `TRUSTED` for
 *   `META-INF/TRUSTED.SF` and `META-INF/TRUSTED.EC`.
 * @property chain the certificate of the signer, then the root of its authority.
 * @since 1.0.0
 */
public class TestSigner internal constructor(public val name: String, public val chain: List<Certificate>) {
    /**
     * The certificate of the signer.
     *
     * @since 1.0.0
     */
    public val certificate: Certificate get() = chain.first()

    /**
     * Shows the name of the signer.
     *
     * @return the signer as text.
     * @since 1.0.0
     */
    override fun toString(): String = "TestSigner($name)"
}
