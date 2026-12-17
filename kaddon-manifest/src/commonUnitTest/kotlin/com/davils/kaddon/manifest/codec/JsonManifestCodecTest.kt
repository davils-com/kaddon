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

package com.davils.kaddon.manifest.codec

import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.manifest.Limits
import com.davils.kaddon.manifest.ViolationCodes
import com.davils.kaddon.manifest.fixture.LEDGER
import com.davils.kaddon.manifest.fixture.bytesOf
import com.davils.kaddon.manifest.fixture.checkEquality
import com.davils.kaddon.manifest.fixture.idOf
import com.davils.kaddon.manifest.fixture.manifestOf
import com.davils.kaddon.manifest.fixture.manifests
import com.davils.kaddon.manifest.fixture.rangeOf
import com.davils.kaddon.manifest.fixture.textOf
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.byteArray
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.io.bytestring.ByteString

private const val MINIMAL: String =
    """{"api":"^1.0","entry":"com.acme.Main","id":"com.acme.billing","name":"Billing","schema":1,"version":"1.0.0"}"""

private const val SCHEMA: String = """"schema":1"""

private const val NAME: String = """"name":"Billing""""

private const val ROOT: String = ""

private const val MAX_SAMPLE: Int = 256

private const val INVALID_UTF_8: Byte = 0xC3.toByte()

private val codec: ManifestCodec = JsonManifestCodec()

private fun decoded(json: String): Outcome<*, ManifestFailure> = codec.decode(bytesOf(json))

private fun failureOf(json: String): ManifestFailure = failureOf(bytesOf(json))

private fun failureOf(bytes: ByteString): ManifestFailure {
    val outcome = codec.decode(bytes)
    return outcome.shouldBeInstanceOf<Outcome.Failure<ManifestFailure>>().failure
}

private fun withMember(member: String): String = MINIMAL.replace(oldValue = SCHEMA, newValue = "$SCHEMA,$member")

private fun swapped(old: String, new: String): String = MINIMAL.replace(oldValue = old, newValue = new)

private fun escapedOf(text: String): String {
    val backslashes = text.replace(oldValue = "\\", newValue = "\\\\")
    return backslashes.replace(oldValue = "\"", newValue = "\\\"")
}

private fun malformed(reason: MalformedReason, at: String = ROOT): ManifestFailure =
    ManifestFailure.Malformed(reason = reason, at = at)

private fun codesOf(json: String): List<Pair<String, String>> {
    val failure = failureOf(json).shouldBeInstanceOf<ManifestFailure.Invalid>()
    return failure.report.violations.map { violation -> violation.path.toString() to violation.code.value }
}

private fun dependencyOf(members: String): String = """"dependencies":[{$members}]"""

class JsonManifestCodecTest : FunSpec({
    context("a manifest that is encoded") {
        test("is written as compact JSON with its members in order") {
            val manifest = manifestOf {
                description = "Bills."
                license = "MIT"
                host = rangeOf("^2.0")
                isolation = Isolation.Process
                vendor(name = "Acme", url = "https://acme.example")
                requires(idOf(LEDGER), rangeOf("^1.4"))
                export("com.acme.z")
                export("com.acme.a")
                uses(Capability("storage.write"))
                uses(Capability("storage.read"))
            }
            textOf(codec.encode(manifest)) shouldBe """{"api":"[1.0.0,2.0.0-0)",""" +
                """"capabilities":["storage.read","storage.write"],""" +
                """"dependencies":[{"id":"$LEDGER","optional":false,"range":"[1.4.0,2.0.0-0)"}],""" +
                """"description":"Bills.","entry":"com.acme.billing.BillingAddon",""" +
                """"exports":["com.acme.a","com.acme.z"],"host":"[2.0.0,3.0.0-0)","id":"com.acme.billing",""" +
                """"isolation":"process","license":"MIT","name":"Billing","schema":1,""" +
                """"vendor":{"name":"Acme","url":"https://acme.example"},"version":"1.0.0"}"""
        }

        test("reads back as the same manifest and the same bytes") {
            checkAll(manifests) { manifest ->
                val bytes = codec.encode(manifest)
                val outcome = codec.decode(bytes)
                outcome.shouldBeInstanceOf<Outcome.Success<*>>().value shouldBe manifest
                codec.encode(manifest) shouldBe bytes
            }
        }
    }

    context("a manifest that is decoded") {
        test("takes the defaults of the members it leaves out") {
            val manifest = decoded(MINIMAL).shouldBeInstanceOf<Outcome.Success<*>>().value
            manifest shouldBe manifestOf { entry = "com.acme.Main" }
        }

        test("reads a dependency as optional only when it says so") {
            val json = withMember(dependencyOf(""""id":"$LEDGER","range":"*","optional":true"""))
            val manifest = decoded(json).shouldBeInstanceOf<Outcome.Success<*>>().value
            manifest shouldBe manifestOf {
                entry = "com.acme.Main"
                optional(idOf(LEDGER))
            }
        }
    }

    context("the structure of a manifest") {
        test("is refused when it is not JSON or not an object") {
            failureOf("{") shouldBe malformed(MalformedReason.Syntax)
            failureOf(ROOT) shouldBe malformed(MalformedReason.Syntax)
            failureOf("﻿$MINIMAL") shouldBe malformed(MalformedReason.Syntax)
            failureOf(ByteString(INVALID_UTF_8, '('.code.toByte())) shouldBe malformed(MalformedReason.Syntax)
            failureOf("[]") shouldBe malformed(MalformedReason.WrongType)
        }

        test("is refused when a member appears twice") {
            failureOf(withMember(""""name":"Other"""")) shouldBe malformed(MalformedReason.Syntax)
        }

        test("is refused when it holds a member the schema does not know") {
            failureOf(withMember(""""extra":1""")) shouldBe malformed(MalformedReason.UnknownMember, at = "\"extra\"")
            failureOf(withMember(""""vendor":{"name":"Acme","mail":"a"}""")) shouldBe
                malformed(MalformedReason.UnknownMember, at = "vendor.\"mail\"")
            failureOf(withMember(dependencyOf(""""id":"$LEDGER","range":"*","scope":"x""""))) shouldBe
                malformed(MalformedReason.UnknownMember, at = "dependencies[0].\"scope\"")
        }

        test("is refused when a required member is missing") {
            val nameless = failureOf(swapped(old = ",$NAME", new = ROOT))
            nameless shouldBe malformed(MalformedReason.MissingMember, at = "name")
            val schemaless = failureOf(swapped(old = ",$SCHEMA", new = ROOT))
            schemaless shouldBe malformed(MalformedReason.MissingMember, at = "schema")
            failureOf(withMember(dependencyOf(""""id":"$LEDGER""""))) shouldBe
                malformed(MalformedReason.MissingMember, at = "dependencies[0].range")
        }

        test("is refused when a member has the wrong type or is null") {
            val wrong = listOf(
                swapped(old = SCHEMA, new = """"schema":"1"""") to "schema",
                swapped(old = NAME, new = """"name":null""") to "name",
                withMember(""""description":7""") to "description",
                withMember(""""exports":"com.acme"""") to "exports",
                withMember(""""exports":[1]""") to "exports[0]",
                withMember(""""vendor":"Acme"""") to "vendor",
                withMember(""""dependencies":["$LEDGER"]""") to "dependencies[0]",
                withMember(dependencyOf(""""id":"$LEDGER","range":"*","optional":"yes"""")) to
                    "dependencies[0].optional",
            )
            wrong.forEach { (json, at) ->
                failureOf(json) shouldBe malformed(MalformedReason.WrongType, at = at)
            }
        }

        test("is refused when its schema is not the one Kaddon reads") {
            val later = failureOf(swapped(old = SCHEMA, new = """"schema":2"""))
            later shouldBe ManifestFailure.UnsupportedSchema(2)
            val negative = failureOf(swapped(old = SCHEMA, new = """"schema":-1"""))
            negative shouldBe ManifestFailure.UnsupportedSchema(-1)
        }
    }

    context("the limits of a manifest") {
        test("refuse more bytes than a manifest may have before anything is parsed") {
            val bytes = ByteArray(Limits.MAX_BYTES + 1) { '{'.code.toByte() }
            failureOf(ByteString(bytes)) shouldBe ManifestFailure.TooLarge(Limits.MAX_BYTES + 1)
        }

        test("refuse deeper nesting, more members and longer texts") {
            val deep = "[".repeat(Limits.MAX_DEPTH + 1) + "]".repeat(Limits.MAX_DEPTH + 1)
            failureOf(withMember(""""exports":$deep""")) shouldBe malformed(MalformedReason.OverLimit)
            val many = (0..Limits.MAX_ENTRIES).joinToString(",") { index -> "\"com.acme.p$index\"" }
            failureOf(withMember(""""exports":[$many]""")) shouldBe malformed(MalformedReason.OverLimit)
            val long = "a".repeat(Limits.MAX_STRING_LENGTH + 1)
            failureOf(withMember(""""description":"$long"""")) shouldBe malformed(MalformedReason.OverLimit)
        }

        test("hold any bytes without throwing") {
            checkAll(Arb.byteArray(length = Arb.int(0..MAX_SAMPLE), content = Arb.byte())) { sample ->
                val outcome = codec.decode(ByteString(sample))
                isSafeToShow(outcome.toString()) shouldBe true
            }
        }
    }

    context("the content of a manifest") {
        test("is validated with every problem reported at once") {
            val json = """{"api":"one","entry":"1x","id":"Billing","name":" ","schema":1,"version":"v1",""" +
                """"host":"two","isolation":"thread","capabilities":["Storage"],""" +
                """"dependencies":[{"id":"-","range":"three"}]}"""
            codesOf(json) shouldBe listOf(
                "id" to ViolationCodes.INVALID_ID.value,
                "version" to ViolationCodes.INVALID_VERSION.value,
                "api" to ViolationCodes.INVALID_RANGE.value,
                "host" to ViolationCodes.INVALID_RANGE.value,
                "isolation" to ViolationCodes.INVALID_ISOLATION.value,
                "dependencies[0].id" to ViolationCodes.INVALID_ID.value,
                "dependencies[0].range" to ViolationCodes.INVALID_RANGE.value,
                "capabilities[0]" to ViolationCodes.INVALID_CAPABILITY.value,
            )
        }

        test("is validated like a manifest that is described once every text is read") {
            val dependency = dependencyOf(""""id":"com.acme.billing","range":"*"""")
            val json = withMember(""""exports":["java.lang"],$dependency""")
            codesOf(json) shouldBe listOf(
                "dependencies[0]" to ViolationCodes.SELF_DEPENDENCY.value,
                "exports[0]" to ViolationCodes.INVALID_EXPORT.value,
            )
        }

        test("never shows hostile text it was handed") {
            HostileFragments.all.forEach { fragment ->
                val escaped = escapedOf(fragment)
                val outcome = decoded(swapped(old = NAME, new = """"name":"$escaped""""))
                isSafeToShow(outcome.toString()) shouldBe true
                val unknown = failureOf(withMember(""""$escaped":1"""))
                isSafeToShow(unknown.toString()) shouldBe true
            }
        }
    }

    context("the failures of the codec") {
        test("are equal by their content") {
            checkEquality(ManifestFailure.TooLarge(1), ManifestFailure.TooLarge(1), ManifestFailure.TooLarge(2))
            checkEquality(
                malformed(MalformedReason.Syntax),
                malformed(MalformedReason.Syntax),
                malformed(MalformedReason.WrongType),
                malformed(MalformedReason.Syntax, at = "name"),
            )
            checkEquality(
                ManifestFailure.UnsupportedSchema(2),
                ManifestFailure.UnsupportedSchema(2),
                ManifestFailure.UnsupportedSchema(-1),
            )
            val blank = swapped(old = "Billing", new = " ")
            val unversioned = swapped(old = "1.0.0", new = "x")
            checkEquality(failureOf(blank), failureOf(blank), failureOf(unversioned))
        }

        test("show their kind and their reasons") {
            ManifestFailure.TooLarge(1).toString() shouldBe "TooLarge(size=1)"
            malformed(MalformedReason.Syntax, at = "name").toString() shouldBe "Malformed(reason=Syntax, at=name)"
            ManifestFailure.UnsupportedSchema(2).toString() shouldBe "UnsupportedSchema(schema=2)"
            val invalid = failureOf(swapped(old = "Billing", new = " "))
            invalid.toString() shouldBe "Invalid(kaddon.manifest.invalid-text)"
            codec.toString() shouldBe "JsonManifestCodec"
        }
    }
})
