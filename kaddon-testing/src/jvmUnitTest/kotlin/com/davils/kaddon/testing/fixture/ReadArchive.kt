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

import kotlinx.io.bytestring.ByteString
import java.io.ByteArrayInputStream
import java.util.jar.JarInputStream

internal class ReadArchive(val contents: Map<String, ByteString>, val signers: Map<String, List<ByteString>>)

private const val META_INF: String = "META-INF/"

private fun isSignature(name: String): Boolean {
    val depth = name.count { character -> character == '/' }
    return name.startsWith(META_INF) && depth == 1
}

internal fun read(archive: ByteString): ReadArchive {
    val contents = linkedMapOf<String, ByteString>()
    val signers = linkedMapOf<String, List<ByteString>>()
    JarInputStream(ByteArrayInputStream(archive.toByteArray()), true).use { input ->
        val entries = generateSequence { input.nextJarEntry }
        entries.forEach { entry ->
            val content = ByteString(input.readBytes())
            if (isSignature(entry.name)) return@forEach
            contents[entry.name] = content
            val paths = entry.codeSigners.orEmpty().map { signer -> signer.signerCertPath }
            val certificates = paths.map { path -> path.certificates.first() }
            signers[entry.name] = certificates.map { certificate -> ByteString(certificate.encoded) }
        }
    }
    return ReadArchive(contents = contents, signers = signers)
}
