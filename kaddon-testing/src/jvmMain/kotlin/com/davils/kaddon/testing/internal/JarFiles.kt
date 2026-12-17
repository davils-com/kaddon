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

package com.davils.kaddon.testing.internal

import kotlin.io.encoding.Base64

private const val LINE_BYTES: Int = 72
private const val BREAK: String = "\r\n"
private const val CONTINUATION: String = " "
private const val DIGEST: String = "SHA-256-Digest"
private const val CREATED_BY: String = "Created-By: kaddon-testing"

internal const val MANIFEST_PATH: String = "META-INF/MANIFEST.MF"

internal val MAIN_SECTION: ByteArray = "Manifest-Version: 1.0$BREAK$CREATED_BY$BREAK$BREAK".encodeToByteArray()

internal fun sectionOf(name: String, digest: ByteArray): ByteArray {
    val header = headerOf("Name: $name")
    return "$header$DIGEST: ${Base64.encode(digest)}$BREAK$BREAK".encodeToByteArray()
}

internal fun signatureFileOf(
    manifestDigest: ByteArray,
    mainDigest: ByteArray,
    sections: List<Pair<String, ByteArray>>,
): ByteArray {
    val text = StringBuilder()
    text.append("Signature-Version: 1.0$BREAK$CREATED_BY$BREAK")
    text.append("$DIGEST-Manifest: ${Base64.encode(manifestDigest)}$BREAK")
    text.append("$DIGEST-Manifest-Main-Attributes: ${Base64.encode(mainDigest)}$BREAK$BREAK")
    sections.forEach { (name, digest) ->
        text.append(headerOf("Name: $name"))
        text.append("$DIGEST: ${Base64.encode(digest)}$BREAK$BREAK")
    }
    return text.toString().encodeToByteArray()
}

internal fun isSignatureRelated(name: String): Boolean {
    val upper = name.uppercase()
    val isInMetaInf = upper.startsWith("META-INF/") && upper.count { character -> character == '/' } == 1
    val isSignature = SIGNATURE_SUFFIXES.any { suffix -> upper.endsWith(suffix) }
    val isSignatureFile = isInMetaInf && isSignature
    return upper == MANIFEST_PATH || isSignatureFile
}

private val SIGNATURE_SUFFIXES: List<String> = listOf(".SF", ".EC", ".RSA", ".DSA")

private fun headerOf(line: String): String {
    val lines = mutableListOf(StringBuilder())
    var size = 0
    line.codePoints().forEach { point ->
        val text = String(Character.toChars(point))
        val width = text.encodeToByteArray().size
        if (size + width > LINE_BYTES) {
            lines += StringBuilder(CONTINUATION)
            size = CONTINUATION.length
        }
        lines.last().append(text)
        size += width
    }
    return lines.joinToString(separator = "") { part -> "$part$BREAK" }
}
