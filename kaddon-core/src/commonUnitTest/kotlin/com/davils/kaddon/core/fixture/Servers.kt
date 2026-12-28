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

package com.davils.kaddon.core.fixture

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonLookup
import com.davils.kaddon.core.addon.AddonSetup
import com.davils.kaddon.core.addon.Unconfigured
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.extension.Extension
import com.davils.kaddon.core.extension.ExtensionPoint
import com.davils.kaddon.core.extension.extensionPoint

internal const val SERVER: String = "test.server"
internal const val GATEWAY: String = "test.gateway"
internal const val ROUTED: String = "test.routed"

internal val Routes = extensionPoint<String>("test.routes")

internal val Guards = extensionPoint<String>("test.guards")

internal val Filters = extensionPoint<String>("test.filters")

internal fun server(trail: Trail, drains: Drains = Drains()) = createAddon<Board>(id = SERVER) {
    val calls = declare(Calls)
    val routes = declare(
        point = Routes,
        drain = { board, leaving ->
            trail.mark("drain:${namesOf(leaving)}")
            drains.onDrain(this, board)
        },
        resume = { board, staying ->
            trail.mark("resume:${namesOf(staying)}")
            drains.onResume(this, board)
        },
    )
    start { Board(greetings = routes, calls = calls) }
    stop { _ -> trail.mark("stop:$SERVER") }
}

internal fun gateway(trail: Trail) = createAddon<String>(id = GATEWAY) {
    listOf(Guards, Filters).forEach { point -> drained(point, trail) }
    start { GATEWAY }
}

internal fun routed(
    trail: Trail,
    id: String = ROUTED,
    vararg required: Addon<*, *, *>,
    more: AddonSetup<Unconfigured, String>.() -> Unit = {},
) = createAddon<String>(id = id) {
    required.forEach { addon -> val _ = requires(addon) }
    extend(Routes, id)
    more()
    start { id }
    stop { _ -> trail.mark("stop:$id") }
}

internal fun AddonLookup.isLive(id: String): Boolean = AddonId(id) in running

private fun AddonSetup<Unconfigured, String>.drained(point: ExtensionPoint<String>, trail: Trail) {
    val _ = declare(
        point = point,
        drain = { _, leaving -> trail.mark("drain:${point.name}:${namesOf(leaving)}") },
        resume = { _, staying -> trail.mark("resume:${point.name}:${namesOf(staying)}") },
    )
}

private fun namesOf(extensions: List<Extension<String>>): List<String> = extensions.map { extension -> extension.value }
