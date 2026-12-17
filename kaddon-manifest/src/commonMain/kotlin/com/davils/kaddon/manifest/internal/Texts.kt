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

package com.davils.kaddon.manifest.internal

import com.davils.kaddon.manifest.Limits
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.version.SemanticVersionRange

private const val SEGMENT_SEPARATOR: Char = '.'
private const val LICENSE_SYMBOLS: String = ".+-():"
private const val JAVA_SYMBOLS: String = "_$"
private const val SECURE_SCHEME: String = "https://"
private const val FIRST_VISIBLE: Char = '!'
private const val LAST_VISIBLE: Char = '~'
private const val SPACE: Char = ' '
private const val DOUBLE_SPACE: String = "  "
private const val SURROGATE_BITS: Int = 10
private const val SUPPLEMENTARY_START: Int = 0x10000
private const val HIGH_START: Int = 0xD800
private const val LOW_START: Int = 0xDC00

private val RESERVED_ROOTS: Set<String> = setOf("java", "javax", "kotlin", "kotlinx")

internal fun isDisplayText(text: String, maxLength: Int): Boolean {
    if (text.isBlank() || text.length > maxLength) return false
    return codePointsOf(text).all(SafeText::isSafe)
}

internal fun isBinaryName(text: String): Boolean {
    if (text.isEmpty() || text.length > Limits.MAX_JAVA_NAME_LENGTH) return false
    return text.split(SEGMENT_SEPARATOR).all(::isJavaIdentifier)
}

internal fun isExportable(text: String): Boolean {
    val root = text.substringBefore(SEGMENT_SEPARATOR)
    return isBinaryName(text) && root !in RESERVED_ROOTS
}

internal fun isLicense(text: String): Boolean {
    val isTrimmed = text.isNotEmpty() && text.first() != SPACE && text.last() != SPACE
    val isSized = text.length <= Limits.MAX_LICENSE_LENGTH && DOUBLE_SPACE !in text
    return isTrimmed && isSized && text.all(::isLicenseCharacter)
}

internal fun isUrl(text: String): Boolean {
    val isSized = text.length in SECURE_SCHEME.length + 1..Limits.MAX_URL_LENGTH
    return isSized && text.startsWith(SECURE_SCHEME) && text.all { char -> char in FIRST_VISIBLE..LAST_VISIBLE }
}

internal fun isUsable(range: SemanticVersionRange): Boolean {
    val text = range.toString()
    return !range.isEmpty && SemanticVersionRange.parseOrNull(text) == range
}

private fun isJavaIdentifier(segment: String): Boolean {
    if (segment.isEmpty()) return false
    val first = segment.first()
    val isStart = isAsciiLetter(first) || first in JAVA_SYMBOLS
    return isStart && segment.all { char -> isAsciiLetter(char) || char.isAsciiDigit() || char in JAVA_SYMBOLS }
}

private fun isLicenseCharacter(char: Char): Boolean =
    isAsciiLetter(char) || char.isAsciiDigit() || char in LICENSE_SYMBOLS || char == SPACE

private fun isAsciiLetter(char: Char): Boolean = char in 'a'..'z' || char in 'A'..'Z'

private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

private fun codePointsOf(text: String): List<Int> {
    val points = mutableListOf<Int>()
    var index = 0
    while (index < text.length) {
        val point = codePointAt(text, index)
        points += point
        index += 1 + (point / SUPPLEMENTARY_START).coerceAtMost(1)
    }
    return points
}

private fun codePointAt(text: String, index: Int): Int {
    val high = text[index]
    val low = text.getOrNull(index + 1)
    if (!high.isHighSurrogate() || low == null || !low.isLowSurrogate()) return high.code
    return SUPPLEMENTARY_START + (high.code - HIGH_START shl SURROGATE_BITS) + (low.code - LOW_START)
}
