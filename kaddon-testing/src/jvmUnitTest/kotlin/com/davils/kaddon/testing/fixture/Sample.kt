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

package com.davils.kaddon.testing.fixture

import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.testing.TestArchives
import com.davils.kaddon.testing.TestManifests
import com.davils.kaddon.testing.TestSigner
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString
import java.io.ByteArrayInputStream
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

internal const val BILLING: String = "com.acme.billing"
internal const val CLASS: String = "com/acme/billing/Billing.class"
internal const val EXTRA: String = "com/acme/billing/Extra.class"

internal val CONTENT: ByteString = "class bytes".encodeToByteString()
internal val OTHER: ByteString = "other bytes".encodeToByteString()

internal class Sample(val archives: TestArchives) {
    val manifest: AddonManifest = TestManifests.manifest(BILLING)
    val unsigned: ByteString = archives.archive(manifest, mapOf(CLASS to CONTENT))
}

internal suspend fun sample(): Sample = Sample(TestArchives.create())

internal fun x509Of(signer: TestSigner): X509Certificate {
    val factory = CertificateFactory.getInstance("X.509")
    val bytes = ByteArrayInputStream(signer.certificate.encoded.toByteArray())
    return factory.generateCertificate(bytes) as X509Certificate
}
