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

import com.davils.kaddon.core.addon.AddonSetup
import com.davils.kaddon.core.addon.Unconfigured
import com.davils.kaddon.core.pipeline.PipelineResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

internal const val BLOCKED: String = "guard"
internal const val REQUEST: String = "request"

internal class Blockade {
    private val entered: CompletableDeferred<Unit> = CompletableDeferred()
    private val gate: CompletableDeferred<Unit> = CompletableDeferred()

    fun addon(trail: Trail, more: AddonSetup<Unconfigured, String>.() -> Unit = {}) = routed(trail) {
        more()
        intercept(Calls, CallPhase) { _ ->
            entered.complete(Unit)
            gate.await()
            context.mark(BLOCKED)
        }
    }

    suspend fun occupy(scope: CoroutineScope, board: Board): Deferred<PipelineResult<String>> {
        val running = scope.async { board.calls.execute(REQUEST, Trail()) }
        entered.await()
        return running
    }

    fun lift() {
        gate.complete(Unit)
    }
}
