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
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Call
import com.davils.kaddon.remote.message.Fault
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.HealthReply
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.Reply
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.mapFailure
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration

internal class Exchange(private val engine: Engine, private val pending: Pending) {
    suspend fun lifecycle(request: Message, signal: Signal, timeout: Duration): Outcome<Unit, CallFailure> {
        signal.requested.value = true
        val sent = completed(engine.send(request))
        return counted(sent.flatMap { awaited(signal = signal, timeout = timeout) })
    }

    suspend fun health(timeout: Duration): Outcome<HealthStatus, CallFailure> {
        val outcome = asked(timeout) { id -> Health(id) }
        return counted(outcome.flatMap { answer -> statusOf(answer) })
    }

    suspend fun <Res> call(
        channel: RemoteChannel<*, Res>,
        payload: ByteString,
        timeout: Duration,
    ): Outcome<Res, CallFailure> {
        val outcome = asked(timeout) { id -> Call(id = id, channel = channel.name, payload = payload) }
        return counted(outcome.flatMap { answer -> responseOf(channel = channel, answer = answer) })
    }

    fun <T> counted(outcome: Outcome<T, CallFailure>): Outcome<T, CallFailure> {
        engine.meters.called(labelOf(outcome))
        return outcome
    }

    private suspend fun awaited(signal: Signal, timeout: Duration): Outcome<Unit, CallFailure> {
        val answer = withTimeoutOrNull(timeout) { signal.answer.await() }
        val _ = signal.answer.complete(Answer.Ended(ByeReason.TimedOut))
        return answer?.let(::outcomeOf) ?: Outcome.Failure(CallFailure.TimedOut)
    }

    private suspend fun asked(timeout: Duration, request: (Long) -> Message): Outcome<Message, CallFailure> =
        pending.open().flatMap { waiter -> exchanged(waiter = waiter, timeout = timeout, request = request) }

    private suspend fun exchanged(
        waiter: Waiter,
        timeout: Duration,
        request: (Long) -> Message,
    ): Outcome<Message, CallFailure> = try {
        val sent = completed(engine.send(request(waiter.id)))
        sent.flatMap { answerOf(waiter = waiter, timeout = timeout) }
    } finally {
        pending.abandon(waiter.id)
    }

    private suspend fun answerOf(waiter: Waiter, timeout: Duration): Outcome<Message, CallFailure> =
        when (val answer = withTimeoutOrNull(timeout) { waiter.answer.await() }) {
            is Answer.Received -> Outcome.Success(answer.message)
            is Answer.Ended -> Outcome.Failure(CallFailure.Closed(answer.reason))
            null -> Outcome.Failure(CallFailure.TimedOut)
        }

    private suspend fun statusOf(answer: Message): Outcome<HealthStatus, CallFailure> {
        val reply = answer as? HealthReply ?: return refusalOf(answer)
        return Outcome.Success(reply.status)
    }

    private suspend fun <Res> responseOf(channel: RemoteChannel<*, Res>, answer: Message): Outcome<Res, CallFailure> {
        val reply = answer as? Reply ?: return refusalOf(answer)
        return channel.response.decode(reply.payload).mapFailure(CallFailure::Malformed)
    }

    private suspend fun refusalOf(answer: Message): Outcome<Nothing, CallFailure> {
        if (answer is Fault) return Outcome.Failure(CallFailure.Faulted(answer.code))
        engine.violate(ProtocolFailure.Unexpected(answer.type))
        return Outcome.Failure(CallFailure.Closed(engine.reason))
    }

    private companion object {
        private const val SUCCESS: String = "Success"
        private const val CLASS_END: Char = '('

        private fun outcomeOf(answer: Answer): Outcome<Unit, CallFailure> = when (answer) {
            is Answer.Received -> Outcome.Success(Unit)
            is Answer.Ended -> Outcome.Failure(CallFailure.Closed(answer.reason))
        }

        private fun labelOf(outcome: Outcome<*, CallFailure>): String = when (outcome) {
            is Outcome.Success -> SUCCESS
            is Outcome.Failure -> outcome.failure.toString().substringBefore(CLASS_END)
        }
    }
}
