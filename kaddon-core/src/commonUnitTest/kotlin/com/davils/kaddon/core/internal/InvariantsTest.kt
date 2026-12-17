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

package com.davils.kaddon.core.internal

import com.davils.kaddon.core.HostBuilder
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.named
import com.davils.kaddon.core.fixture.testDispatcher
import com.davils.kaddon.core.fixture.withScope
import com.davils.kore.core.identity.UuidV7
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec

private val Tasked = createAddon<String>(id = "test.tasked") {
    shutdown { _ -> }
    start { "tasked" }
}

class InvariantsTest : FunSpec({
    context("an addon that did not start") {
        test("has no work after the start and no shutdown tasks to register") {
            withScope { scope ->
                val builder = HostBuilder(UuidV7.random())
                builder.named()
                builder.install(Tasked)
                val environment = Environment(builder.build(), scope, testDispatcher())
                val member = environment.topology.members.single()
                shouldThrow<IllegalStateException> { Lifecycle(environment).started(member) }
                shouldThrow<IllegalStateException> { member.register(environment.shutdown) }
            }
        }
    }
})
