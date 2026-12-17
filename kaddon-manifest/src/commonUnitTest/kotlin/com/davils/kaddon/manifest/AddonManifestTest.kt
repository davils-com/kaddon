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

package com.davils.kaddon.manifest

import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.manifest.fixture.BILLING
import com.davils.kaddon.manifest.fixture.ENTRY
import com.davils.kaddon.manifest.fixture.LEDGER
import com.davils.kaddon.manifest.fixture.NAME
import com.davils.kaddon.manifest.fixture.checkEquality
import com.davils.kaddon.manifest.fixture.idOf
import com.davils.kaddon.manifest.fixture.manifestOf
import com.davils.kaddon.manifest.fixture.rangeOf
import com.davils.kaddon.manifest.fixture.refusalsOf
import com.davils.kaddon.manifest.fixture.versionOf
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.version.SemanticVersionRange
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

private const val API_PACKAGE: String = "com.acme.billing.api"
private const val READ: String = "storage.read"
private const val VENDOR: String = "Acme"
private const val URL: String = "https://acme.example"
private const val FIRST: String = "1.0.0"
private const val SCATTERED: Int = 70
private const val LICENSE: String = "Apache-2.0 OR (MIT WITH Classpath-exception-2.0)"

class AddonManifestTest : FunSpec({
    context("a manifest that is described") {
        test("holds every part it was given") {
            val manifest = manifestOf {
                description = "Bills the ledger."
                license = LICENSE
                host = rangeOf("^2.0")
                api = rangeOf("^1.0")
                isolation = Isolation.Process
                vendor(name = VENDOR, url = URL)
                requires(idOf(LEDGER), rangeOf("^1.4"))
                optional(idOf("com.acme.audit"))
                export(API_PACKAGE)
                uses(Capability(READ))
            }
            manifest.schema shouldBe Manifests.SCHEMA
            manifest.id shouldBe idOf(BILLING)
            manifest.version shouldBe versionOf(FIRST)
            manifest.name shouldBe NAME
            manifest.description shouldBe "Bills the ledger."
            manifest.license shouldBe LICENSE
            manifest.host shouldBe rangeOf("^2.0")
            manifest.api shouldBe rangeOf("^1.0")
            manifest.entry shouldBe ENTRY
            manifest.isolation shouldBe Isolation.Process
            manifest.vendor?.name shouldBe VENDOR
            manifest.vendor?.url shouldBe URL
            manifest.dependencies.map { dependency -> dependency.isOptional } shouldContainExactly listOf(false, true)
            manifest.dependencies.first().range shouldBe rangeOf("^1.4")
            manifest.exports shouldBe setOf(API_PACKAGE)
            manifest.capabilities shouldBe setOf(Capability(READ))
        }

        test("has defaults for every optional part") {
            val manifest = manifestOf()
            manifest.description shouldBe null
            manifest.vendor shouldBe null
            manifest.license shouldBe null
            manifest.host shouldBe null
            manifest.api shouldBe SemanticVersionRange.caret(ApiVersion.CURRENT)
            manifest.isolation shouldBe Isolation.InProcess
            manifest.dependencies shouldBe emptyList()
            ApiVersion.CURRENT shouldBe versionOf(FIRST)
        }

        test("refuses a change after it was built") {
            val builder = ManifestBuilder(id = idOf(BILLING), version = versionOf(FIRST))
            builder.name = NAME
            builder.entry = ENTRY
            val _ = builder.build()
            shouldThrow<IllegalStateException> { builder.name = "Other" }
            shouldThrow<IllegalStateException> { builder.description = "other" }
            shouldThrow<IllegalStateException> { builder.license = "MIT" }
            shouldThrow<IllegalStateException> { builder.host = SemanticVersionRange.ANY }
            shouldThrow<IllegalStateException> { builder.api = SemanticVersionRange.ANY }
            shouldThrow<IllegalStateException> { builder.entry = "a.B" }
            shouldThrow<IllegalStateException> { builder.isolation = Isolation.Process }
            shouldThrow<IllegalStateException> { builder.vendor(name = VENDOR) }
            shouldThrow<IllegalStateException> { builder.requires(idOf(LEDGER)) }
            shouldThrow<IllegalStateException> { builder.export(API_PACKAGE) }
            shouldThrow<IllegalStateException> { builder.uses(Capability(READ)) }
        }

        test("throws a report of every problem at once") {
            val refusal = shouldThrow<ValidationException> {
                manifestOf {
                    name = ""
                    entry = "1nvalid"
                }
            }
            refusal.report.errors.map { violation -> violation.code } shouldContainExactly listOf(
                ViolationCodes.INVALID_TEXT,
                ViolationCodes.INVALID_ENTRY,
            )
        }
    }

    context("the texts of a manifest") {
        test("are bounded and show nothing that could deceive a reader") {
            refusalsOf { name = " " } shouldBe listOf("name" to ViolationCodes.INVALID_TEXT)
            refusalsOf { name = "a".repeat(Limits.MAX_NAME_LENGTH + 1) } shouldBe
                listOf("name" to ViolationCodes.INVALID_TEXT)
            refusalsOf { description = "a".repeat(Limits.MAX_DESCRIPTION_LENGTH + 1) } shouldBe
                listOf("description" to ViolationCodes.INVALID_TEXT)
            refusalsOf { vendor(name = "") } shouldBe listOf("vendor.name" to ViolationCodes.INVALID_TEXT)
            HostileFragments.all.forEach { fragment ->
                val hostile = "Billing$fragment"
                val refusals = refusalsOf { name = hostile }
                refusals.isEmpty() shouldBe isSafeToShow(hostile)
            }
            val forged = refusalsOf { name = HostileFragments.FORGED_LOG_LINE }
            forged shouldBe listOf("name" to ViolationCodes.INVALID_TEXT)
        }

        test("accept letters of every script and characters outside the basic plane") {
            refusalsOf { name = "Abrechnung für Büros 計算 💶" } shouldBe emptyList()
            refusalsOf { name = "a".repeat(Limits.MAX_NAME_LENGTH) } shouldBe emptyList()
        }

        test("hold a license of the characters of an SPDX expression") {
            refusalsOf { license = LICENSE } shouldBe emptyList()
            val tooLong = "a".repeat(Limits.MAX_LICENSE_LENGTH + 1)
            val refused = listOf("", " MIT", "MIT ", "MIT  OR Apache-2.0", "MIT;", tooLong)
            refused.forEach { text -> refusalsOf { license = text } shouldBe listOf("license" to LICENSE_CODE) }
        }

        test("hold an https address of visible ASCII characters") {
            refusalsOf { vendor(name = VENDOR, url = URL) } shouldBe emptyList()
            val refused = listOf("http://acme.example", "https://", "https://acme example", "https://acme.example/ü")
            refused.forEach { url ->
                refusalsOf { vendor(name = VENDOR, url = url) } shouldBe listOf("vendor.url" to URL_CODE)
            }
            val long = "https://" + "a".repeat(Limits.MAX_URL_LENGTH)
            refusalsOf { vendor(name = VENDOR, url = long) } shouldBe listOf("vendor.url" to URL_CODE)
        }
    }

    context("the entry point and the exports of a manifest") {
        test("are binary names of Java") {
            listOf("Main", "com.acme.Main", "com.acme.Outer\$Inner", "_a.\$b.C1").forEach { text ->
                refusalsOf { entry = text } shouldBe emptyList()
            }
            listOf("", ".com.Main", "com.Main.", "com..Main", "com.1Main", "com.Ma-in", "com.Mäin").forEach { text ->
                refusalsOf { entry = text } shouldBe listOf("entry" to ViolationCodes.INVALID_ENTRY)
            }
            val longest = "a".repeat(Limits.MAX_JAVA_NAME_LENGTH)
            refusalsOf { entry = longest } shouldBe emptyList()
            refusalsOf { entry = longest + "a" } shouldBe listOf("entry" to ViolationCodes.INVALID_ENTRY)
        }

        test("never lie below the packages of the platform") {
            listOf("java.util", "javax", "kotlin.collections", "kotlinx.coroutines", "com..acme").forEach { text ->
                refusalsOf { export(text) } shouldBe listOf("exports[0]" to ViolationCodes.INVALID_EXPORT)
            }
            refusalsOf { export("javafx.scene") } shouldBe emptyList()
        }

        test("are exported once") {
            refusalsOf {
                export(API_PACKAGE)
                export(API_PACKAGE)
            } shouldBe listOf(
                "exports[0]" to ViolationCodes.DUPLICATE_EXPORT,
                "exports[1]" to ViolationCodes.DUPLICATE_EXPORT,
            )
        }
    }

    context("the dependencies and capabilities of a manifest") {
        test("never name the addon itself or another addon twice") {
            refusalsOf {
                requires(idOf(BILLING))
                requires(idOf(LEDGER))
                optional(idOf(LEDGER))
            } shouldBe listOf(
                "dependencies[0]" to ViolationCodes.SELF_DEPENDENCY,
                "dependencies[1]" to ViolationCodes.DUPLICATE_DEPENDENCY,
                "dependencies[2]" to ViolationCodes.DUPLICATE_DEPENDENCY,
            )
        }

        test("name ranges that hold a version") {
            refusalsOf { requires(idOf(LEDGER), SemanticVersionRange.NONE) } shouldBe
                listOf("dependencies[0]" to RANGE_CODE)
            refusalsOf { host = SemanticVersionRange.NONE } shouldBe listOf("host" to RANGE_CODE)
            refusalsOf { api = SemanticVersionRange.NONE } shouldBe listOf("api" to RANGE_CODE)
        }

        test("name ranges that read back from their own text") {
            val majors = 0..SCATTERED
            val wide = majors.fold(SemanticVersionRange.NONE) { range, major ->
                range union SemanticVersionRange.exactly(versionOf("$major.0.0"))
            }
            refusalsOf { api = wide } shouldBe listOf("api" to RANGE_CODE)
        }

        test("declare a capability once") {
            refusalsOf {
                uses(Capability(READ))
                uses(Capability(READ))
            } shouldBe listOf(
                "capabilities[0]" to ViolationCodes.DUPLICATE_CAPABILITY,
                "capabilities[1]" to ViolationCodes.DUPLICATE_CAPABILITY,
            )
        }

        test("are bounded in number") {
            val tooMany = Limits.MAX_ENTRIES + 4
            refusalsOf {
                repeat(tooMany) { index ->
                    requires(idOf("com.acme.a$index"))
                    export("com.acme.p$index")
                    uses(Capability("storage.c$index"))
                }
            } shouldBe listOf(
                "dependencies" to ViolationCodes.TOO_MANY_ENTRIES,
                "exports" to ViolationCodes.TOO_MANY_ENTRIES,
                "capabilities" to ViolationCodes.TOO_MANY_ENTRIES,
            )
        }
    }

    context("the values of a manifest") {
        test("are equal by their content and show ids and versions only") {
            val manifest = manifestOf { vendor(name = VENDOR, url = URL) }
            checkEquality(
                manifest,
                manifestOf { vendor(name = VENDOR, url = URL) },
                manifestOf(version = "1.0.1") { vendor(name = VENDOR, url = URL) },
                manifestOf { vendor(name = VENDOR) },
            )
            manifest.toString() shouldBe "AddonManifest($BILLING@1.0.0)"
            val vendor = checkNotNull(manifest.vendor)
            val same = checkNotNull(manifestOf { vendor(name = VENDOR, url = URL) }.vendor)
            checkEquality(vendor, same, checkNotNull(manifestOf { vendor(name = "Other", url = URL) }.vendor))
            vendor.toString() shouldBe "Vendor(\"$VENDOR\")"
        }

        test("show a dependency with its range") {
            val manifest = manifestOf {
                requires(idOf(LEDGER), rangeOf("^1.0"))
                optional(idOf("com.acme.audit"), rangeOf("^2.0"))
            }
            val (required, optional) = manifest.dependencies
            required.toString() shouldBe "$LEDGER [1.0.0,2.0.0-0)"
            optional.toString() shouldBe "com.acme.audit [2.0.0,3.0.0-0) (optional)"
            checkEquality(
                required,
                manifestOf { requires(idOf(LEDGER), rangeOf("^1.0")) }.dependencies.first(),
                optional,
                manifestOf { optional(idOf(LEDGER), rangeOf("^1.0")) }.dependencies.first(),
                manifestOf { requires(idOf(LEDGER), rangeOf("^2.0")) }.dependencies.first(),
            )
        }

        test("escape a hostile vendor wherever it is shown") {
            val hostile = HostileFragments.all.joinToString("")
            val vendor = Vendor(name = hostile, url = null)
            isSafeToShow(vendor.toString()) shouldBe true
            vendor.toString() shouldNotContain HostileFragments.ESCAPE
        }
    }
})

private val LICENSE_CODE = ViolationCodes.INVALID_LICENSE
private val URL_CODE = ViolationCodes.INVALID_URL
private val RANGE_CODE = ViolationCodes.INVALID_RANGE
