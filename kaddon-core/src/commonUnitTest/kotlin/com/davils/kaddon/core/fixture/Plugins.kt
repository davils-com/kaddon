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
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.extension.extensionPoint
import com.davils.kaddon.core.pipeline.PipelinePhase
import com.davils.kaddon.core.pipeline.pipelineDefinition

internal const val BASE: String = "test.base"

internal val Greetings = extensionPoint<String>("test.greetings")

internal val CallPhase = PipelinePhase("call")

internal val Calls = pipelineDefinition<String, Trail>("test.calls") { phase(CallPhase) }

internal val Base = createAddon<Board>(id = BASE) {
    val greetings = declare(Greetings)
    val calls = declare(Calls)
    start { Board(greetings = greetings, calls = calls) }
}

internal fun plugin(id: String, vararg required: Addon<*, *, *>) = createAddon<String>(id = id) {
    required.forEach { addon -> val _ = requires(addon) }
    extend(Greetings, id)
    intercept(Calls, CallPhase) { subject ->
        context.mark("$id:$subject")
        proceed()
    }
    start { id }
}
