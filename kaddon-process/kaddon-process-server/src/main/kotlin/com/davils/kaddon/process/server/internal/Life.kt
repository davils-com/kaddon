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

import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.process.server.ProcessFailure
import com.davils.kaddon.process.server.Timeouts
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kaddon.remote.session.ServerSession
import com.davils.kaddon.remote.session.SessionState
import com.davils.knot.process.ProcessResult
import com.davils.knot.process.RunningProcess
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal class Life(
    private val process: RunningProcess,
    val session: ServerSession,
    private val timeouts: Timeouts,
) {
    private val reported: MutableStateFlow<HealthStatus> = MutableStateFlow(HealthStatus.Up)

    val status: StateFlow<HealthStatus> = reported.asStateFlow()

    suspend fun watch(): ProcessFailure = race(::closed, ::exited, ::heartbeat)

    suspend fun end() {
        val _ = session.stop()
        session.close()
        val _ = withTimeoutOrNull(timeouts.stop) { process.await() }
        process.terminate()
    }

    suspend fun terminate(reason: ByeReason) {
        session.close(reason)
        process.terminate()
    }

    private suspend fun closed(): ProcessFailure {
        val closed = session.state.filterIsInstance<SessionState.Closed>().first()
        return ProcessFailure.Disconnected(closed.reason)
    }

    private suspend fun exited(): ProcessFailure = exitedOf(process.await())

    private suspend fun heartbeat(): ProcessFailure {
        while (true) {
            delay(timeouts.heartbeat)
            val answer = session.health()
            if (answer.failureOrNull() == CallFailure.TimedOut) return ProcessFailure.Unresponsive
            reported.value = answer.getOrNull() ?: HealthStatus.Down
        }
    }

    companion object {
        fun exitedOf(result: ProcessResult): ProcessFailure =
            ProcessFailure.Exited((result as? ProcessResult.Exited)?.exitCode)

        fun reasonOf(failure: ProcessFailure): ByeReason {
            if (failure == ProcessFailure.Unresponsive) return ByeReason.TimedOut
            return ByeReason.Failed
        }
    }
}
