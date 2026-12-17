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

import com.davils.kaddon.archive.Limits
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kore.core.outcome.Outcome
import kotlinx.io.bytestring.ByteString

private const val META_INF: String = "META-INF/"
private const val SEPARATOR: Char = '/'
private const val EXTENSION: Char = '.'
private const val SIGNATURE_FILE: String = ".SF"

internal const val JAR_MANIFEST: String = "META-INF/MANIFEST.MF"

private val SIGNATURE_SUFFIXES: List<String> = listOf(SIGNATURE_FILE, ".RSA", ".DSA", ".EC")

internal fun isSignatureFile(name: String): Boolean {
    val upper = name.uppercase()
    val rest = upper.removePrefix(META_INF)
    val isDirectChild = upper.startsWith(META_INF) && SEPARATOR !in rest
    return isDirectChild && SIGNATURE_SUFFIXES.any { suffix -> rest.endsWith(suffix) }
}

internal fun isExempt(name: String): Boolean = name.equals(JAR_MANIFEST, ignoreCase = true) || isSignatureFile(name)

internal fun blocksOf(entries: Map<String, ByteString>): Outcome<List<SignatureBlock>, VerificationFailure> {
    val files = entries.keys.filter(::isSignatureFile)
    val groups = files.groupBy { name -> name.uppercase().substringBeforeLast(EXTENSION) }
    val failure = countFailureOf(groups.size)
    if (failure != null) return Outcome.Failure(failure)
    return groups.values.traversed { group -> blockOf(group, entries) }
}

private fun countFailureOf(groups: Int): VerificationFailure? {
    if (groups == 0) return VerificationFailure.Unsigned
    return VerificationFailure.TooManySigners.takeIf { groups > Limits.MAX_SIGNERS }
}

private fun blockOf(
    group: List<String>,
    entries: Map<String, ByteString>,
): Outcome<SignatureBlock, VerificationFailure> {
    val (signatureFile, block) = pairOf(group) ?: return Outcome.Failure(VerificationFailure.Malformed)
    val signature = SignatureBlock(block = entries.getValue(block), signatureFile = entries.getValue(signatureFile))
    return Outcome.Success(signature)
}

private fun pairOf(group: List<String>): Pair<String, String>? {
    val signatureFile = group.singleOrNull { name -> name.uppercase().endsWith(SIGNATURE_FILE) } ?: return null
    val block = group.singleOrNull { name -> name != signatureFile }
    return block?.let { found -> signatureFile to found }
}
