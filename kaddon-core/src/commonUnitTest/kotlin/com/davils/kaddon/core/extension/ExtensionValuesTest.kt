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

package com.davils.kaddon.core.extension

import com.davils.kaddon.core.HostIdentityBuilder
import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.fixture.checkEquality
import com.davils.kaddon.core.internal.Contribution
import com.davils.kaddon.core.internal.DeclaredPoint
import com.davils.konfetti.core.TopicKey
import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow

private const val ROUTES: String = "test.routes"
private const val PATH: String = "/billing"
private const val OTHER: String = "test.other"

private val one: AddonId = AddonId("test.one")
private val two: AddonId = AddonId("test.two")

class ExtensionValuesTest : FunSpec({
    context("an extension point") {
        test("has a name, a class, a cardinality and keys") {
            val point = extensionPoint<String>(ROUTES) {
                cardinality = Cardinality.Single
                key { route -> route.uppercase() }
            }
            point.name shouldBe ROUTES
            point.type shouldBe String::class
            point.cardinality shouldBe Cardinality.Single
            point.keyOf(PATH) shouldBe "/BILLING"
            point.toString() shouldBe "ExtensionPoint($ROUTES)"
            val plain = extensionPoint<String>(ROUTES)
            plain.cardinality shouldBe Cardinality.Multiple
            plain.keyOf(PATH) shouldBe null
        }

        test("refuses a name that is not a dotted lower-case name") {
            val tooLong = "a".repeat(Limits.MAX_NAME_LENGTH + 1)
            listOf("", "Routes", "test..routes", "test.", tooLong).forEach { name ->
                val refused = shouldThrow<ValidationException> { extensionPoint<String>(name) }
                val errors = refused.report.errors
                errors.single().code shouldBe ViolationCodes.INVALID_NAME
            }
        }

        test("cannot be changed once it was built") {
            val builder = ExtensionPointBuilder(ROUTES, String::class)
            val _ = builder.build()
            shouldThrow<IllegalStateException> { builder.cardinality = Cardinality.Single }
            shouldThrow<IllegalStateException> { builder.key { route -> route } }
        }
    }

    context("an extension") {
        test("is equal by its addon, its value, its order and its key and never shows its value") {
            val extension = Extension(addon = one, value = PATH, order = 1, key = PATH)
            checkEquality(
                extension,
                Extension(addon = one, value = PATH, order = 1, key = PATH),
                Extension(addon = two, value = PATH, order = 1, key = PATH),
                Extension(addon = one, value = "/other", order = 1, key = PATH),
                Extension(addon = one, value = PATH, order = 2, key = PATH),
                Extension(addon = one, value = PATH, order = 1, key = null),
            )
            extension.toString() shouldBe "Extension(addon=test.one, order=1, key=\"$PATH\")"
            val unkeyed = Extension(addon = one, value = PATH, order = 0, key = null)
            unkeyed.toString() shouldBe "Extension(addon=test.one, order=0, key=none)"
        }

        test("escapes a hostile key") {
            HostileFragments.all.forEach { fragment ->
                val extension = Extension(addon = one, value = 1, order = 0, key = fragment)
                isSafeToShow(extension.toString()) shouldBe true
            }
        }

        test("is published on a point only with a value of the class of the point") {
            val point = DeclaredPoint(extensionPoint<String>(ROUTES))
            val numbers = extensionPoint<Int>(ROUTES)
            val fitting = Contribution(
                point = point.point,
                addon = one,
                value = PATH,
                order = 0,
                key = null,
                sequence = 0,
            )
            val misfit = Contribution(point = numbers, addon = two, value = 1, order = 0, key = null, sequence = 1)
            point.publish(listOf(fitting, misfit))
            point.view.values.value shouldBe listOf(Extension(addon = one, value = PATH, order = 0, key = null))
        }

        test("is listed in a view of its point") {
            val values = MutableStateFlow(listOf(Extension(addon = one, value = 1, order = 0, key = null)))
            Extensions(point = ROUTES, values = values).toString() shouldBe "Extensions($ROUTES, 1)"
        }
    }

    context("the events of extensions") {
        test("are equal by their host, their point and their addon") {
            val builder = HostIdentityBuilder(UuidV7.random())
            builder.name = "atlas"
            builder.version = SemanticVersion.parse("1.0.0")
            val host = builder.build()
            val other = HostIdentityBuilder(UuidV7.random())
            other.name = "beacon"
            other.version = SemanticVersion.parse("1.0.0")
            val beacon = other.build()
            checkEquality(
                ExtensionEvent.Added(host, ROUTES, one),
                ExtensionEvent.Added(host, ROUTES, one),
                ExtensionEvent.Added(beacon, ROUTES, one),
                ExtensionEvent.Added(host, OTHER, one),
                ExtensionEvent.Added(host, ROUTES, two),
            )
            checkEquality(
                ExtensionEvent.Removed(host, ROUTES, one),
                ExtensionEvent.Removed(host, ROUTES, one),
                ExtensionEvent.Removed(beacon, ROUTES, one),
                ExtensionEvent.Removed(host, OTHER, one),
                ExtensionEvent.Removed(host, ROUTES, two),
            )
            ExtensionEvent.Added(host, ROUTES, one).toString() shouldBe
                "Added(host=$host, point=$ROUTES, addon=test.one)"
            ExtensionEvent.Removed(host, ROUTES, one).toString() shouldBe
                "Removed(host=$host, point=$ROUTES, addon=test.one)"
            ExtensionEvent.TOPIC.toString() shouldBe TopicKey<ExtensionEvent>("kaddon.extension").toString()
        }
    }

    context("the refusals of extensions") {
        test("are equal by their kind, their point and their detail and escape a key") {
            checkEquality(
                ExtensionRefusal.DuplicateKey(point = ROUTES, key = PATH),
                ExtensionRefusal.DuplicateKey(point = ROUTES, key = PATH),
                ExtensionRefusal.DuplicateKey(point = ROUTES, key = "/other"),
                ExtensionRefusal.DuplicateKey(point = OTHER, key = PATH),
                ExtensionRefusal.SingleTaken(ROUTES),
            )
            checkEquality(
                ExtensionRefusal.LimitReached(ROUTES, 1),
                ExtensionRefusal.LimitReached(ROUTES, 1),
                ExtensionRefusal.LimitReached(ROUTES, 2),
            )
            ExtensionRefusal.UnknownPoint(ROUTES).toString() shouldBe "UnknownPoint(point=$ROUTES)"
            ExtensionRefusal.LimitReached(ROUTES, 2).toString() shouldBe "LimitReached(point=$ROUTES, limit=2)"
            val duplicate = ExtensionRefusal.DuplicateKey(point = ROUTES, key = PATH)
            duplicate.toString() shouldBe "DuplicateKey(point=$ROUTES, key=\"$PATH\")"
            ExtensionRefusal.DuplicateKey(point = ROUTES, key = PATH).key shouldBe PATH
            ExtensionRefusal.LimitReached(ROUTES, 2).limit shouldBe 2
            ExtensionRefusal.WrongType(ROUTES).code shouldBe ViolationCodes.WRONG_EXTENSION_TYPE
            ExtensionRefusal.DuplicatePoint(ROUTES).code shouldBe ViolationCodes.DUPLICATE_POINT
            val hostile = ExtensionRefusal.DuplicateKey(point = ROUTES, key = HostileFragments.all.joinToString(""))
            isSafeToShow(hostile.toString()) shouldBe true
        }
    }
})
