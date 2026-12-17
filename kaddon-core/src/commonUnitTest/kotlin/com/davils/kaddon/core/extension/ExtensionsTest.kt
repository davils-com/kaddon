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

import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.keyOf
import com.davils.kaddon.core.fixture.named
import com.davils.kaddon.core.fixture.refusalsOf
import com.davils.kaddon.core.fixture.testHost
import com.davils.kaddon.core.fixture.withScope
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe

private const val ROUTER: String = "test.router"
private const val FIRST: String = "test.first"
private const val SECOND: String = "test.second"
private const val ROUTES: String = "test.routes"
private const val HOME: String = "/home"

private val Routes = extensionPoint<String>(ROUTES) { key { route -> route } }
private val Main = extensionPoint<String>("test.main") { cardinality = Cardinality.Single }
private val Numbers = extensionPoint<Int>(ROUTES)
private val Exploding = extensionPoint<String>("test.exploding") { key { _ -> error("no key") } }

private val Router = createAddon<Extensions<String>>(id = ROUTER) {
    val routes = declare(Routes)
    start { routes }
}

private val Mains = createAddon<Extensions<String>>(id = "test.mains") {
    val mains = declare(Main)
    start { mains }
}

private fun extending(id: String, vararg routes: Pair<String, Int>) = createAddon<String>(id = id) {
    routes.forEach { (route, order) -> extend(Routes, route, order) }
    start { id }
}

private fun maining(id: String) = createAddon<String>(id = id) {
    extend(Main, id)
    start { id }
}

private val Counting = createAddon<String>(id = "test.counting") {
    extend(Numbers, 1)
    start { "counting" }
}

private val Rival = createAddon<String>(id = "test.rival") {
    val _ = declare(Numbers)
    start { "rival" }
}

private val LongKey = createAddon<String>(id = "test.long-key") {
    extend(Routes, "/".repeat(Limits.MAX_KEY_LENGTH + 1))
    start { "long" }
}

private val Exploder = createAddon<String>(id = "test.exploder") {
    extend(Exploding, HOME)
    start { "exploder" }
}

class ExtensionsTest : FunSpec({
    context("the extensions of a point") {
        test("are ordered by their order, then by the start of their addons, then by their sequence") {
            withScope { scope ->
                val first = extending(FIRST, "/b" to 0, "/a" to 0, "/z" to -1)
                val second = extending(SECOND, "/c" to 0)
                val host = testHost(scope) {
                    install(second)
                    install(Router)
                    install(first)
                }
                host.start()
                val routes = checkNotNull(host.addons.find(Router))
                val values = routes.values.value
                values.map { extension -> extension.value } shouldBe listOf("/z", "/c", "/b", "/a")
                values.map { extension -> extension.addon } shouldBe listOf(
                    AddonId(FIRST),
                    AddonId(SECOND),
                    AddonId(FIRST),
                    AddonId(FIRST),
                )
                values.first().key shouldBe "/z"
                routes.point shouldBe ROUTES
                host.stop()
            }
        }

        test("are empty when no addon extends the point") {
            withScope { scope ->
                val host = testHost(scope) { install(Router) }
                host.start()
                checkNotNull(host.addons.find(Router)).values.value shouldBe emptyList()
                host.stop()
            }
        }

        test("hold a single extension of a point that takes one") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(Mains)
                    install(maining(FIRST))
                }
                host.start()
                val mains = checkNotNull(host.addons.find(Mains)).values
                mains.value.single().value shouldBe FIRST
                host.stop()
            }
        }
    }

    context("a host that is built") {
        test("refuses an extension of a point no addon declares") {
            refusalsOf {
                named()
                install(extending(FIRST, HOME to 0))
            } shouldBe listOf(keyOf(FIRST) to ViolationCodes.UNKNOWN_POINT)
        }

        test("refuses a second addon that declares a point of the same name") {
            refusalsOf {
                named()
                install(Router)
                install(Rival)
            } shouldBe listOf(keyOf("test.rival") to ViolationCodes.DUPLICATE_POINT)
        }

        test("refuses an extension with a value of another class than its point") {
            refusalsOf {
                named()
                install(Router)
                install(Counting)
            } shouldBe listOf(keyOf("test.counting") to ViolationCodes.WRONG_EXTENSION_TYPE)
        }

        test("refuses a second extension of a point that takes one") {
            refusalsOf {
                named()
                install(Mains)
                install(maining(FIRST))
                install(maining(SECOND))
            } shouldBe listOf(keyOf(SECOND) to ViolationCodes.SINGLE_TAKEN)
        }

        test("refuses an extension with the key of another") {
            refusalsOf {
                named()
                install(Router)
                install(extending(FIRST, HOME to 0))
                install(extending(SECOND, HOME to 1))
            } shouldBe listOf(keyOf(SECOND) to ViolationCodes.DUPLICATE_KEY)
        }

        test("refuses the extensions beyond the limit of the host") {
            refusalsOf {
                named()
                limits { extensions = 2 }
                install(Router)
                install(extending(FIRST, "/a" to 0, "/b" to 0, "/c" to 0))
            } shouldBe listOf(keyOf(FIRST) to ViolationCodes.TOO_MANY_EXTENSIONS)
        }

        test("refuses the setup of an addon whose key is too long or cannot be derived") {
            refusalsOf {
                named()
                install(Router)
                install(LongKey)
                install(Exploder)
            } shouldContainExactlyInAnyOrder listOf(
                keyOf("test.long-key") to ViolationCodes.INVALID_SETUP,
                keyOf("test.exploder") to ViolationCodes.INVALID_SETUP,
            )
        }
    }
})
