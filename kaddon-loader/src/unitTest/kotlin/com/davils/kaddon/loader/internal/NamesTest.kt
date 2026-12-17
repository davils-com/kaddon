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

package com.davils.kaddon.loader.internal

import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.archiveReader
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.loader.Limits
import com.davils.kaddon.loader.fixture.manifestOf
import com.davils.kaddon.testing.TestArchives
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

private const val MAX_SEGMENTS: Int = 6
private const val CLASS_ENTRY: String = "a/b/C.class"

private val SEGMENTS: Arb<String> = Arb.element(listOf("a", "B", "_", "$", "1", "-", "", " ", "ä", "/", "\\", ".."))

private val HOSTILE: Arb<String> = Arb.element(HostileFragments.all)

class NamesTest : FunSpec({
    context("a package name") {
        test("is made of identifiers of characters that are shown as they are") {
            isPackageName("com.acme.billing") shouldBe true
            isPackageName("a") shouldBe true
            isPackageName("a".repeat(Limits.MAX_NAME_LENGTH)) shouldBe true
            isPackageName("a".repeat(Limits.MAX_NAME_LENGTH + 1)) shouldBe false
            listOf("", ".", "a.", ".a", "a..b", "1a", "a-b", "a b", "a/b").forEach { name ->
                isPackageName(name) shouldBe false
            }
        }

        test("built from any segments is accepted only when every segment is an identifier") {
            checkAll(Arb.list(SEGMENTS, 1..MAX_SEGMENTS)) { segments ->
                val name = segments.joinToString(".")
                val isExpected = segments.all { segment ->
                    val isStarted = segment.isNotEmpty() && Character.isJavaIdentifierStart(segment[0])
                    isStarted && segment.all(Character::isJavaIdentifierPart)
                }
                isPackageName(name) shouldBe isExpected
            }
        }

        test("with a hostile fragment is accepted only when it is shown as it is") {
            checkAll(HOSTILE) { fragment ->
                val name = "a.$fragment"
                if (isPackageName(name)) isSafeToShow(name) shouldBe true
            }
            checkAll(Arb.string()) { text ->
                if (isPackageName(text)) isSafeToShow(text) shouldBe true
            }
        }
    }

    context("the entries of an archive") {
        test("give the packages of their directories") {
            resourcePackageOf("root.txt") shouldBe ""
            resourcePackageOf(CLASS_ENTRY) shouldBe "a.b"
            resourcePackageOf("META-INF/services/x") shouldBe null
            classOf(CLASS_ENTRY) shouldBe "a.b.C"
            classOf("a/b/C.txt") shouldBe null
            classOf("a-b/C.class") shouldBe null
            entryOf("a.b.C") shouldBe CLASS_ENTRY
            packageOf("C") shouldBe ""
        }

        test("are served unless they are the manifest or a signature of the jar") {
            val served = listOf(CLASS_ENTRY, "META-INF/services/x", "META-INF/a/B.SF", "META-INF/kaddon/addon.json")
            served.forEach { name -> isServed(name) shouldBe true }
            listOf("META-INF/MANIFEST.MF", "META-INF/A.SF", "META-INF/A.RSA", "META-INF/A.DSA", "META-INF/A.EC")
                .forEach { name -> isServed(name) shouldBe false }
            isServed("META-INF/SIG-A") shouldBe false
        }

        test("are shown quoted, escaped and bounded") {
            shown("a.B") shouldBe "\"a.B\""
            HostileFragments.all.forEach { fragment -> isSafeToShow(shown("a.$fragment")) shouldBe true }
            shown("a".repeat(Limits.MAX_NAME_LENGTH)).length shouldBeLessThan Limits.MAX_SHOWN_NAME_LENGTH * 2
            checkAll(Arb.string().map(::shown)) { text -> text shouldStartWith "\"" }
        }
    }

    context("the name of a class") {
        test("is its simple name, or a stand-in for a class without one") {
            nameOf(IllegalStateException::class) shouldBe "IllegalStateException"
            val anonymous = object : Throwable() {}
            nameOf(anonymous::class) shouldBe "Throwable"
        }
    }

    context("an archive loader without a verifier") {
        test("refuses every archive") {
            val archives = TestArchives.create()
            val bytes = archives.archive(manifestOf("addons.billing"))
            val read = archiveReader().read(ArchiveSource.of(bytes))
            val archive = checkNotNull(read.getOrNull())
            MissingVerifier.verify(archive).failureOrNull() shouldBe VerificationFailure.Unsigned
            MissingVerifier.toString() shouldBe "MissingVerifier"
        }
    }
})
