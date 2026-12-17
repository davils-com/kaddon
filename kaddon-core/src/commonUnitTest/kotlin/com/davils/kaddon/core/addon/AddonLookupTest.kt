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

package com.davils.kaddon.core.addon

import com.davils.kaddon.core.fixture.Seen
import com.davils.kaddon.core.fixture.testHost
import com.davils.kaddon.core.fixture.withScope
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow

private const val EARLY: String = "test.early"
private const val LATE: String = "test.late"

private val Early = createAddon<String>(id = EARLY) { start { EARLY } }

private val Late: Addon<*, *, String> = createAddon<String>(id = LATE) {
    requires(Middle)
    start { LATE }
}

private val Middle: Addon<*, *, Seen> = createAddon<Seen>(id = "test.middle") {
    requires(Early)
    start {
        Seen(atStart = addons.running, laterAtStart = addons.find(Late), earlierAtStart = addons.find(Early))
    }
}

private fun watching(afterStart: MutableStateFlow<List<AddonId>>) = createAddon<String>(id = "test.watching") {
    start { "watching" }
    started { afterStart.value = addons.running }
}

class AddonLookupTest : FunSpec({
    context("the lookup during a start") {
        test("sees only the addons that started before") {
            withScope { scope ->
                val host = testHost(scope) {
                    install(Late)
                    install(Middle)
                    install(Early)
                }
                host.start()
                val seen = checkNotNull(host.addons.find(Middle))
                seen.atStart shouldBe listOf(AddonId(EARLY))
                seen.laterAtStart shouldBe null
                seen.earlierAtStart shouldBe EARLY
                host.addons.find(Late) shouldBe LATE
                host.stop()
            }
        }
    }

    context("the lookup after the start") {
        test("sees every addon") {
            withScope { scope ->
                val afterStart = MutableStateFlow(emptyList<AddonId>())
                val host = testHost(scope) {
                    install(watching(afterStart))
                    install(Early)
                }
                host.start()
                afterStart.value shouldBe listOf(AddonId("test.watching"), AddonId(EARLY))
                host.stop()
            }
        }
    }

    context("the lookup by id") {
        test("hands out an instance only of the class the caller names") {
            withScope { scope ->
                val host = testHost(scope) { install(Early) }
                host.start()
                host.addons.find(AddonId(EARLY), String::class) shouldBe EARLY
                host.addons.find(AddonId(EARLY), Int::class) shouldBe null
                host.addons.find(AddonId("test.absent"), String::class) shouldBe null
                host.addons.toString() shouldBe "AddonLookup(installed=[$EARLY])"
                host.stop()
                host.addons.find(Early) shouldBe null
            }
        }
    }
})
