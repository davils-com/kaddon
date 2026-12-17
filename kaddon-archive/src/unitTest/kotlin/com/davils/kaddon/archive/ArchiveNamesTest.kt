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

package com.davils.kaddon.archive

import com.davils.kaddon.archive.fixture.CONTENT
import com.davils.kaddon.archive.fixture.failureOf
import com.davils.kaddon.archive.fixture.rawWithManifest
import com.davils.kaddon.archive.fixture.readOf
import com.davils.kaddon.testing.TestArchives
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll

private const val ITERATIONS: Int = 300
private const val DEPTH: Int = 3
private const val NAME_LENGTH: Int = 16
private const val SUFFIX_LENGTH: Int = 20
private const val UPPER: String = "com/A.class"
private const val BACKSLASHED: String = """com\acme\Evil.class"""

private val FRAGMENTS: Arb<String> = Arb.element(
    "a", "B", "..", ".", "/", "\\", "", "%2e%2e", "\u0000", "‮", "​", "ſ", "ﬁ", "C:", "~", " ", "\n",
)

private fun shown(name: String): String = "\"$name\""

private fun invalid(name: String, problem: NameProblem): ArchiveFailure =
    ArchiveFailure.InvalidName(shown(name), problem)

private fun isSafePath(name: String): Boolean {
    val segments = name.removeSuffix("/").split("/")
    val isRelative = !name.startsWith("/") && '\\' !in name
    val hasNoDots = segments.none { segment -> segment.isEmpty() || segment == "." || segment == ".." }
    return isRelative && hasNoDots && isSafeToShow(name)
}

class ArchiveNamesTest : FunSpec({
    context("the name of an entry") {
        test("is refused unless it is a safe relative path") {
            val archives = TestArchives.create()
            val refusals = listOf(
                "" to invalid("", NameProblem.Empty),
                "/etc/passwd" to invalid("/etc/passwd", NameProblem.Absolute),
                BACKSLASHED to invalid(BACKSLASHED.replace(oldValue = "\\", newValue = "\\\\"), NameProblem.Backslash),
                "com/../../Evil.class" to invalid("com/../../Evil.class", NameProblem.DotSegment),
                "./Evil.class" to invalid("./Evil.class", NameProblem.DotSegment),
                "com//Evil.class" to invalid("com//Evil.class", NameProblem.EmptySegment),
                "com/acme//" to invalid("com/acme//", NameProblem.EmptySegment),
            )
            refusals.forEach { (name, failure) ->
                failureOf(archives.rawWithManifest(name to CONTENT)) shouldBe failure
            }
        }

        test("with a character that is not shown as it is is refused, and shown escaped") {
            val archives = TestArchives.create()
            HostileFragments.all.forEach { fragment ->
                val name = "com/acme/Evil$fragment.class"
                val failure = failureOf(archives.rawWithManifest(name to CONTENT))
                val isRefused = failure is ArchiveFailure.InvalidName
                val stored = name.encodeToByteArray().decodeToString()
                isRefused shouldBe (!isSafeToShow(stored) || '\\' in stored)
                isSafeToShow(failure?.toString().orEmpty()) shouldBe true
            }
            val failure = failureOf(archives.rawWithManifest("Evil‮.class" to CONTENT))
            failure.shouldBeInstanceOf<ArchiveFailure.InvalidName>()
            failure.problem shouldBe NameProblem.UnsafeCharacter
        }

        test("longer than the limit is refused before anything else, shown shortened") {
            val archives = TestArchives.create()
            val name = "../" + "a".repeat(Limits.MAX_NAME_LENGTH)
            val failure = failureOf(archives.rawWithManifest(name to CONTENT)) { nameLength = NAME_LENGTH }
            failure.shouldBeInstanceOf<ArchiveFailure.OverLimit>()
            failure.limit shouldBe LimitKind.NameLength
            val shownLength = failure.entry?.length ?: 0
            shownLength shouldBeLessThan Limits.MAX_SHOWN_NAME_LENGTH + SUFFIX_LENGTH
        }

        test("deeper than the limit is refused") {
            val archives = TestArchives.create()
            val name = "a/b/c/D.class"
            failureOf(archives.rawWithManifest(name to CONTENT)) { depth = DEPTH } shouldBe
                ArchiveFailure.OverLimit(LimitKind.Depth, shown(name))
            val shallow = readOf(archives.rawWithManifest("a/b/C.class" to CONTENT)) { depth = DEPTH }
            val entries = shallow.getOrNull()?.entries.orEmpty()
            entries.keys shouldContain "a/b/C.class"
        }

        test("built from hostile fragments is either refused or a safe relative path") {
            val archives = TestArchives.create()
            checkAll(ITERATIONS, Arb.list(FRAGMENTS, range = 1..6)) { fragments ->
                val name = fragments.joinToString("") + "/X.class"
                val read = readOf(archives.rawWithManifest(name to CONTENT))
                val isAccepted = read is Outcome.Success
                isAccepted shouldBe isSafePath(name)
                isSafeToShow(read.toString()) shouldBe true
            }
        }
    }

    context("two entries") {
        test("of the same name are refused") {
            val archives = TestArchives.create()
            val bytes = archives.rawWithManifest(UPPER to CONTENT, UPPER to CONTENT)
            failureOf(bytes) shouldBe ArchiveFailure.Duplicate(shown(UPPER))
        }

        test("of names that fold to the same name are refused") {
            val archives = TestArchives.create()
            val pairs = listOf(
                UPPER to "com/a.class",
                "com/ſ.class" to "com/s.class",
                "com/ﬁle.class" to "com/file.class",
                "com/acme" to "com/acme/",
                "META-INF/kaddon/ADDON.json" to "META-INF/kaddon/addon.json",
            )
            pairs.forEach { (first, second) ->
                val bytes = archives.rawArchive(listOf(first to CONTENT, second to CONTENT))
                failureOf(bytes) shouldBe ArchiveFailure.Collision(shown(second))
            }
        }
    }
})
