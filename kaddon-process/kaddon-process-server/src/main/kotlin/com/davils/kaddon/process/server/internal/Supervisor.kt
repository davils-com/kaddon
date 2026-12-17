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

package com.davils.kaddon.process.server.internal

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonContext
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonOrigin
import com.davils.kaddon.core.addon.Unconfigured
import com.davils.kaddon.core.addon.UnconfiguredBuilder
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.process.server.ProcessEvent
import com.davils.kaddon.process.server.ProcessFailedException
import com.davils.kaddon.process.server.ProcessFailure
import com.davils.kaddon.process.server.RemoteAddon
import com.davils.kaddon.process.server.RemoteState
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kore.core.outcome.getOrElse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class Supervisor(private val options: Options, private val launching: Launching, first: Life) {
    private val lives: MutableStateFlow<Life> = MutableStateFlow(first)
    private val states: MutableStateFlow<RemoteState> = MutableStateFlow(RemoteState.Running)
    private val supervision: MutableStateFlow<Job> = MutableStateFlow(CompletableDeferred(Unit))
    private val stopping: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private var restarts: Int = 0

    val id: AddonId = launching.id

    val current: StateFlow<Life> = lives.asStateFlow()

    val relay: Relay = launching.relay

    val state: StateFlow<RemoteState> = states.asStateFlow()

    val remote: RemoteAddon = Proxy(this)

    val origin: AddonOrigin = ProcessOrigin(this)

    val addon: Addon<UnconfiguredBuilder, Unconfigured, RemoteAddon> = createAddon<RemoteAddon>(id.value) {
        start {
            attach(this)
            remote
        }
        stop { _ -> stop() }
        health { _ -> health() }
    }

    suspend fun stop() {
        stopping.value = true
        supervision.value.cancelAndJoin()
        lives.value.end()
        states.value = RemoteState.Stopped
        relay.end()
    }

    suspend fun terminate() {
        lives.value.terminate(ByeReason.Failed)
    }

    private fun attach(context: AddonContext) {
        started()
        supervision.value = context.scope.launch { supervise(context) }
    }

    private fun health(): HealthStatus = lives.value.status.value

    private suspend fun supervise(context: AddonContext) {
        try {
            val cause = lived(lives.value, context.scope)
            val final = options.restart.restarting(cause) { restarted(context) }
            gaveUp(final)
        } finally {
            withContext(NonCancellable) { ended() }
        }
    }

    private suspend fun ended() {
        relay.end()
        if (!stopping.value) terminate()
    }

    private suspend fun restarted(context: AddonContext): ProcessFailure {
        val life = launching.launch().getOrElse { failure ->
            lost(failure, context.scope)
            return failure
        }
        lives.value = life
        restarts += 1
        started()
        val _ = context.recovered()
        return lived(life, context.scope)
    }

    private suspend fun lived(life: Life, scope: CoroutineScope): ProcessFailure {
        val failure = life.watch()
        life.terminate(Life.reasonOf(failure))
        lost(failure, scope)
        return failure
    }

    private fun started() {
        states.value = RemoteState.Running
        options.emit(ProcessEvent.Started(addon = id, restarts = restarts))
        options.log.started(addon = id, restarts = restarts)
    }

    private fun lost(failure: ProcessFailure, scope: CoroutineScope) {
        states.value = RemoteState.Restarting
        options.emit(ProcessEvent.Lost(addon = id, failure = failure))
        options.log.lost(addon = id, failure = failure)
        scope.launch(start = CoroutineStart.UNDISPATCHED) { throw ProcessFailedException(failure) }
    }

    private fun gaveUp(failure: ProcessFailure) {
        states.value = RemoteState.Failed
        relay.end()
        options.emit(ProcessEvent.GaveUp(addon = id, failure = failure))
        options.log.gaveUp(addon = id, failure = failure)
    }
}
