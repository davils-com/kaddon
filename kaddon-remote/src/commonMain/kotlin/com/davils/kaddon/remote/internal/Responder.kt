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

package com.davils.kaddon.remote.internal

import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.remote.CorrelationProblem
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.message.Call
import com.davils.kaddon.remote.message.Fault
import com.davils.kaddon.remote.message.FaultCode
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.HealthReply
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.Reply
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.outcome.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore

internal class Responder(
    private val engine: Engine,
    private val scope: CoroutineScope,
    private val phase: StateFlow<ClientPhase>,
    maxInFlight: Int,
) {
    private val handlers: MutableStateFlow<Map<ChannelName, Handler>> = MutableStateFlow(emptyMap())
    private val probe: MutableStateFlow<(suspend () -> HealthStatus)?> = MutableStateFlow(null)
    private val serving: Semaphore = Semaphore(maxInFlight)
    private val lastCall: MutableStateFlow<Long> = MutableStateFlow(0L)

    fun serve(name: ChannelName, handler: Handler) {
        handlers.update { current -> current + (name to handler) }
    }

    fun probe(check: suspend () -> HealthStatus) {
        probe.value = check
    }

    suspend fun called(call: Call) {
        if (call.id <= lastCall.value) {
            return engine.violate(ProtocolFailure.Correlation(CorrelationProblem.Duplicate, call.id))
        }
        lastCall.value = call.id
        dispatched(call)
    }

    suspend fun probed(health: Health) {
        val check = probe.value ?: return faulted(health.id, FaultCode.Unavailable)
        served(health.id) {
            val status = attempted { check() }
            status.fold(
                onSuccess = { value -> HealthReply(id = health.id, status = value) },
                onFailure = { faultOf(health.id, FaultCode.Failed) },
            )
        }
    }

    private suspend fun dispatched(call: Call) {
        if (phase.value != ClientPhase.Running) return faulted(call.id, FaultCode.Unavailable)
        val handler = handlers.value[call.channel] ?: return faulted(call.id, FaultCode.UnknownChannel)
        served(call.id) {
            when (val answer = handler.answer(call.payload)) {
                is Outcome.Success -> Reply(id = call.id, payload = answer.value)
                is Outcome.Failure -> faultOf(call.id, answer.failure)
            }
        }
    }

    private suspend fun served(id: Long, answer: suspend () -> Message) {
        if (!serving.tryAcquire()) return faulted(id, FaultCode.Busy)
        scope.launch {
            try {
                val _ = engine.send(answer())
            } finally {
                serving.release()
            }
        }
    }

    private suspend fun faulted(id: Long, code: FaultCode) {
        val _ = engine.send(faultOf(id, code))
    }

    private fun faultOf(id: Long, code: FaultCode): Fault {
        engine.meters.faulted(code.name)
        return Fault(id = id, code = code)
    }
}
