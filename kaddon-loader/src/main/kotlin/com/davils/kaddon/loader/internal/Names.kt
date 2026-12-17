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

package com.davils.kaddon.loader.internal

import com.davils.kaddon.loader.Limits
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlin.reflect.KClass

private const val DOT: Char = '.'
private const val SLASH: Char = '/'
private const val CLASS_SUFFIX: String = ".class"
private const val UNNAMED_TYPE: String = "Throwable"
private const val META_INF: String = "META-INF/"
private const val JAR_MANIFEST: String = "META-INF/MANIFEST.MF"
private const val SIGNATURE_PREFIX: String = "META-INF/SIG-"
private val SIGNATURE_SUFFIXES: List<String> = listOf(".SF", ".RSA", ".DSA", ".EC")
private val RESERVED_ROOTS: Set<String> = setOf("java", "javax", "kotlin")
private const val INTERNAL_SEGMENT: String = "internal"

internal fun shown(name: String): String = SafeText.quoted(name, Limits.MAX_SHOWN_NAME_LENGTH)

internal fun nameOf(type: KClass<*>): String = type.simpleName ?: UNNAMED_TYPE

internal fun isWithin(name: String, prefix: String): Boolean = name == prefix || name.startsWith(prefix + DOT)

internal fun isExposedWithin(name: String, prefix: String): Boolean {
    if (!isWithin(name = name, prefix = prefix)) return false
    val below = name.removePrefix(prefix).split(DOT)
    return INTERNAL_SEGMENT !in below
}

internal fun isPackageName(text: String): Boolean {
    if (text.isEmpty() || text.length > Limits.MAX_NAME_LENGTH) return false
    return text.split(DOT).all(::isIdentifier)
}

internal fun isBinaryName(text: String): Boolean = isPackageName(text)

internal fun isReserved(packageName: String): Boolean = packageName.substringBefore(DOT) in RESERVED_ROOTS

internal fun packageOf(className: String): String = className.substringBeforeLast(DOT, missingDelimiterValue = "")

internal fun entryOf(className: String): String = className.replace(oldChar = DOT, newChar = SLASH) + CLASS_SUFFIX

internal fun classOf(entry: String): String? {
    if (!entry.endsWith(CLASS_SUFFIX)) return null
    val path = entry.removeSuffix(CLASS_SUFFIX)
    val name = path.replace(oldChar = SLASH, newChar = DOT)
    return name.takeIf(::isBinaryName)
}

internal fun resourcePackageOf(name: String): String? {
    val directory = name.substringBeforeLast(SLASH, missingDelimiterValue = "")
    if (directory.isEmpty()) return directory
    val packageName = directory.replace(oldChar = SLASH, newChar = DOT)
    return packageName.takeIf(::isPackageName)
}

internal fun isServed(entry: String): Boolean {
    if (!entry.startsWith(META_INF)) return true
    val isTopLevel = entry.indexOf(SLASH, META_INF.length) < 0
    val isSignatureFile = isTopLevel && SIGNATURE_SUFFIXES.any(entry::endsWith)
    return entry != JAR_MANIFEST && !entry.startsWith(SIGNATURE_PREFIX) && !isSignatureFile
}

private fun isIdentifier(segment: String): Boolean {
    if (segment.isEmpty()) return false
    val points = segment.codePoints().toArray()
    val isStarted = Character.isJavaIdentifierStart(points.first())
    return isStarted && points.all(::isIdentifierPart)
}

private fun isIdentifierPart(point: Int): Boolean {
    val isPart = Character.isJavaIdentifierPart(point) && !Character.isIdentifierIgnorable(point)
    return isPart && SafeText.isSafe(point)
}
