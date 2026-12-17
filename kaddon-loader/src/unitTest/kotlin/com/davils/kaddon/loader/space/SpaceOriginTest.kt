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

package com.davils.kaddon.loader.space

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.loader.LoaderEvent
import com.davils.kaddon.loader.fixture.awaitEvent
import com.davils.kaddon.loader.fixture.loaded
import com.davils.kaddon.loader.fixture.withLoader
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.withContext

private const val BILLING: String = "addons.billing"

class SpaceOriginTest : FunSpec({
    context("the origin of an addon loaded from an archive") {
        test("names the addon and the digest of its archive") {
            withLoader { bench ->
                val origin = bench.loaded(BILLING).origin.shouldBeInstanceOf<SpaceOrigin>()
                origin.addon shouldBe AddonId(BILLING)
                origin.description shouldBe origin.digest.toString()
                origin.toString() shouldBe "SpaceOrigin(addon=$BILLING, digest=${origin.digest}, isReleased=false)"
            }
        }

        test("sets the context class loader while code of the addon runs and restores it afterwards") {
            withLoader { bench ->
                val origin = bench.loaded(BILLING).origin.shouldBeInstanceOf<SpaceOrigin>()
                val space = checkNotNull(origin.space)
                val thread = Thread.currentThread()
                val before = thread.contextClassLoader
                origin.enter { Thread.currentThread().contextClassLoader } shouldBeSameInstanceAs space
                thread.contextClassLoader shouldBeSameInstanceAs before
                withContext(origin.context) { Thread.currentThread().contextClassLoader } shouldBeSameInstanceAs space
                Thread.currentThread().contextClassLoader shouldBeSameInstanceAs before
            }
        }

        test("once released, leaves the context class loader alone and releases only once") {
            withLoader { bench ->
                val origin = bench.loaded(BILLING).origin.shouldBeInstanceOf<SpaceOrigin>()
                val _ = bench.loader.unload(AddonId(BILLING))
                origin.release()
                origin.space shouldBe null
                val before = Thread.currentThread().contextClassLoader
                origin.enter { Thread.currentThread().contextClassLoader } shouldBeSameInstanceAs before
                withContext(origin.context) { Thread.currentThread().contextClassLoader } shouldBeSameInstanceAs before
                origin.toString() shouldBe "SpaceOrigin(addon=$BILLING, digest=${origin.digest}, isReleased=true)"
                val _ = bench.awaitEvent<LoaderEvent.Collected>()
                bench.events.payloads.filterIsInstance<LoaderEvent.Collected>() shouldHaveSize 1
            }
        }
    }
})
