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

import com.davils.kaddon.archive.ArchiveFailure
import com.davils.kaddon.archive.ArchiveLimits
import com.davils.kaddon.archive.LimitKind
import com.davils.kaddon.archive.NameProblem
import java.text.Normalizer

private const val SEPARATOR: Char = '/'
private const val BACKSLASH: Char = '\\'
private const val CURRENT: String = "."
private const val PARENT: String = ".."

private val NAME_RULES: List<Pair<NameProblem, (String) -> Boolean>> = listOf(
    NameProblem.Empty to String::isEmpty,
    NameProblem.UnsafeCharacter to { name -> !isShownAsIs(name) },
    NameProblem.Backslash to { name -> BACKSLASH in name },
    NameProblem.Absolute to { name -> name.startsWith(SEPARATOR) },
    NameProblem.EmptySegment to { name -> segmentsOf(name).any(String::isEmpty) },
    NameProblem.DotSegment to { name -> segmentsOf(name).any { segment -> segment == CURRENT || segment == PARENT } },
)

private val NESTED_SUFFIXES: List<String> = listOf(".jar", ".zip", ".war", ".ear", ".jmod")

internal fun refusalOf(name: String, limits: ArchiveLimits): ArchiveFailure? {
    val isTooLong = name.length > limits.nameLength
    if (isTooLong) return ArchiveFailure.OverLimit(LimitKind.NameLength, shown(name))
    val invalid = problemOf(name)?.let { problem -> ArchiveFailure.InvalidName(entry = shown(name), problem = problem) }
    return invalid ?: depthOf(name, limits)
}

internal fun foldedOf(name: String): String {
    val path = name.removeSuffix(SEPARATOR.toString())
    val normalized = Normalizer.normalize(path, Normalizer.Form.NFKC)
    val upper = normalized.uppercase()
    return upper.lowercase()
}

internal fun isNested(name: String): Boolean {
    val lower = name.lowercase()
    return NESTED_SUFFIXES.any { suffix -> lower.endsWith(suffix) }
}

internal fun isManifestName(name: String): Boolean {
    val isFile = !name.endsWith(SEPARATOR) && !isNested(name) && !isExempt(name)
    return isFile && problemOf(name) == null
}

private fun problemOf(name: String): NameProblem? {
    val broken = NAME_RULES.firstOrNull { (_, isBroken) -> isBroken(name) }
    return broken?.first
}

private fun depthOf(name: String, limits: ArchiveLimits): ArchiveFailure? {
    val isTooDeep = segmentsOf(name).size > limits.depth
    return ArchiveFailure.OverLimit(LimitKind.Depth, shown(name)).takeIf { isTooDeep }
}

private fun segmentsOf(name: String): List<String> {
    val path = name.removeSuffix(SEPARATOR.toString())
    return path.split(SEPARATOR)
}
