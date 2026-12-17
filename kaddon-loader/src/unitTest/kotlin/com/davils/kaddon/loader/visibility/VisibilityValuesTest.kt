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

package com.davils.kaddon.loader.visibility

import com.davils.kaddon.core.Host
import com.davils.kaddon.loader.Limits
import com.davils.kaddon.loader.ViolationCodes
import com.davils.kaddon.loader.fixture.checkEquality
import com.davils.kaddon.loader.fixture.spaceOf
import com.davils.kaddon.loader.fixture.withLoader
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

private const val SQL: String = "java.sql"
private const val INVALID_NAMES: Int = 4
private const val ACME: String = "com.acme.api"

private fun sharedOf(block: SharedPackagesBuilder.() -> Unit): SharedPackages {
    val builder = SharedPackagesBuilder()
    builder.block()
    return builder.build()
}

private fun platformOf(block: PlatformAccessBuilder.() -> Unit): PlatformAccess {
    val builder = PlatformAccessBuilder()
    builder.block()
    return builder.build()
}

private fun visibilityOf(block: VisibilityBuilder.() -> Unit): Visibility {
    val builder = VisibilityBuilder()
    builder.block()
    return builder.build()
}

class VisibilityValuesTest : FunSpec({
    context("the shared packages") {
        test("contain the defaults and the packages that are shared, with their subpackages") {
            val shared = sharedOf { share(ACME) }
            shared.packages shouldContainAll SharedPackages.DEFAULTS + ACME
            (ACME in shared) shouldBe true
            ("$ACME.billing" in shared) shouldBe true
            ("com.acme.apis" in shared) shouldBe false
            ("kotlinx.serialization" in shared) shouldBe false
            ("kotlin.collections" in shared) shouldBe true
            sharedOf { hasDefaults = false }.packages shouldBe emptySet()
            sharedOf {} shouldBe SharedPackages.DEFAULT
        }

        test("are equal by their packages and show their count") {
            checkEquality(sharedOf { share(ACME) }, sharedOf { share(ACME) }, sharedOf {})
            sharedOf { hasDefaults = false }.toString() shouldBe "SharedPackages(packages=0)"
        }

        test("refuse invalid names and too many names") {
            val invalid = shouldThrow<ValidationException> {
                sharedOf {
                    share("")
                    share("a..b")
                    share("1a")
                    share("a.b-c")
                }
            }
            invalid.report.errors.size shouldBe INVALID_NAMES
            invalid.report.errors.all { violation -> violation.code == ViolationCodes.INVALID_NAME } shouldBe true
            val many = shouldThrow<ValidationException> {
                sharedOf {
                    hasDefaults = false
                    repeat(Limits.MAX_PACKAGES + 2) { index -> share("p$index") }
                }
            }
            many.report.errors.map { violation -> violation.code } shouldBe listOf(ViolationCodes.TOO_MANY_NAMES)
        }

        test("refuse every hostile name") {
            val accepted = HostileFragments.all.filter { fragment ->
                runCatching { sharedOf { share("a.$fragment") } }.isSuccess
            }
            accepted.all(::isSafeToShow) shouldBe true
            accepted.size shouldBeLessThan HostileFragments.all.size
            checkAll(Arb.string(maxSize = Limits.MAX_NAME_LENGTH + 2)) { name ->
                val shared = runCatching { sharedOf { share(name) } }
                val failure = shared.exceptionOrNull()
                (failure == null || failure is ValidationException) shouldBe true
            }
        }
    }

    context("the access to the platform") {
        test("denies the defaults and the packages and modules that are denied") {
            val access = platformOf {
                deny(SQL)
                denyModule("java.desktop")
            }
            access.isDenied(packageName = SQL, moduleName = SQL) shouldBe true
            access.isDenied(packageName = "java.awt", moduleName = "java.desktop") shouldBe true
            access.isDenied(packageName = "jdk.internal.misc", moduleName = "java.base") shouldBe true
            access.isDenied(packageName = "sun.misc", moduleName = "jdk.unsupported") shouldBe true
            access.isDenied(packageName = "java.util", moduleName = "java.base") shouldBe false
            val open = platformOf { hasDefaults = false }
            open.isDenied(packageName = "sun.misc", moduleName = "jdk.unsupported") shouldBe false
            platformOf {} shouldBe PlatformAccess.DEFAULT
        }

        test("is equal by what it denies and shows its counts") {
            checkEquality(
                platformOf { deny(SQL) },
                platformOf { deny(SQL) },
                platformOf {},
                platformOf { denyModule(SQL) },
            )
            PlatformAccess.DEFAULT.toString() shouldBe "PlatformAccess(deniedPackages=3, deniedModules=1)"
        }

        test("refuses invalid names and too many names") {
            val invalid = shouldThrow<ValidationException> {
                platformOf {
                    deny("a..b")
                    denyModule("")
                }
            }
            invalid.report.errors.size shouldBe 2
            val many = shouldThrow<ValidationException> {
                platformOf {
                    repeat(Limits.MAX_PACKAGES + 2) { index -> deny("p$index") }
                    repeat(Limits.MAX_MODULES + 2) { index -> denyModule("m$index") }
                }
            }
            many.report.errors.map { violation -> violation.code } shouldBe
                listOf(ViolationCodes.TOO_MANY_NAMES, ViolationCodes.TOO_MANY_NAMES)
        }
    }

    context("the visibility of a class space") {
        test("defaults to the loader of the host, the shared defaults and the default platform access") {
            val visibility = visibilityOf {}
            visibility.hostLoader shouldBeSameInstanceAs Host::class.java.classLoader
            visibility.shared shouldBe SharedPackages.DEFAULT
            visibility.platform shouldBe PlatformAccess.DEFAULT
            visibility.toString() shouldBe
                "Visibility(shared=${SharedPackages.DEFAULT}, platform=${PlatformAccess.DEFAULT})"
        }

        test("is equal by its loader and its packages") {
            val other = ClassLoader.getPlatformClassLoader()
            checkEquality(
                visibilityOf {},
                visibilityOf {},
                visibilityOf { hostLoader = other },
                visibilityOf { shared { share(ACME) } },
                visibilityOf { platform { deny(SQL) } },
            )
        }
    }

    context("the routes of a class space") {
        test("are shown by their names") {
            listOf(Route.Platform, Route.Host, Route.Own, Route.Denied).map(Route::toString) shouldBe
                listOf("Platform", "Host", "Own", "Denied")
        }

        test("to a dependency are equal by the identity of its space") {
            withLoader { bench ->
                val space = bench.spaceOf("addons.billing")
                val other = bench.spaceOf("addons.base")
                checkEquality(Route.Dependency(space), Route.Dependency(space), Route.Dependency(other))
                Route.Dependency(space).toString() shouldBe "Dependency(addon=addons.billing)"
                space.visibility.route("java.lang.String") shouldBe Route.Platform
                space.visibility.route("addons.billing.Entry") shouldBe Route.Own
                space.visibility.routeResource("META-INF/services/a") shouldBe Route.Own
                space.visibility.route("a..b") shouldBe Route.Denied
                space.visibility.route("javax.acme.Fake") shouldBe Route.Denied
                space.visibility.route("com.acme.Fake") shouldBe Route.Denied
                space.visibility.toString() shouldBe "DeclaredVisibility(imports=0, own=1)"
            }
        }
    }
})
