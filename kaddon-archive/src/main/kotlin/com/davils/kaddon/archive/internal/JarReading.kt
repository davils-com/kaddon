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

package com.davils.kaddon.archive.internal

import kotlinx.io.bytestring.ByteString
import java.io.ByteArrayInputStream
import java.io.OutputStream
import java.security.CodeSigner
import java.util.jar.JarEntry
import java.util.jar.JarInputStream
import java.util.jar.Manifest

internal fun jarViewOf(bytes: ByteString): JarView {
    JarInputStream(ByteArrayInputStream(bytes.toByteArray()), true).use { jar ->
        val signers = linkedMapOf<String, Set<ByteString>>()
        generateSequence { jar.nextJarEntry }.forEach { entry ->
            val _ = jar.transferTo(OutputStream.nullOutputStream())
            if (!entry.isDirectory) signers[entry.name] = leavesOf(entry)
        }
        return JarView(signers = signers, hasManifest = jar.manifest != null)
    }
}

internal fun signedNamesOf(signatureFile: ByteString): Set<String> {
    val parsed = Manifest(ByteArrayInputStream(signatureFile.toByteArray()))
    val sections = parsed.entries
    return sections.keys.toSet()
}

private fun leavesOf(entry: JarEntry): Set<ByteString> {
    val codeSigners = entry.codeSigners.orEmpty()
    return codeSigners.mapTo(linkedSetOf(), ::leafOf)
}

private fun leafOf(signer: CodeSigner): ByteString {
    val certificates = signer.signerCertPath.certificates
    return ByteString(certificates.first().encoded)
}
