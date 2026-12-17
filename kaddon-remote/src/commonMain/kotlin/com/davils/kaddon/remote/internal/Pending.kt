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

import com.davils.kaddon.remote.CorrelationProblem
import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kore.core.outcome.Outcome
import kotlinx.coroutines.flow.MutableStateFlow

internal class Pending(private val maxInFlight: Int) {
    private val table: MutableStateFlow<Table> = MutableStateFlow(Table.EMPTY)

    fun open(): Outcome<Waiter, CallFailure> {
        while (true) {
            val current = table.value
            val refusal = refusalOf(current)
            if (refusal != null) return Outcome.Failure(refusal)
            val waiter = Waiter(current.lastId + 1)
            val next = Table(
                lastId = waiter.id,
                waiting = current.waiting + (waiter.id to waiter),
                abandoned = current.abandoned,
                ended = null,
            )
            if (table.compareAndSet(expect = current, update = next)) return Outcome.Success(waiter)
        }
    }

    fun settle(id: Long, message: Message): ProtocolFailure.Correlation? {
        val waiter = take(id) ?: return ProtocolFailure.Correlation(problemOf(id), id)
        waiter.answer.complete(Answer.Received(message))
        return null
    }

    fun abandon(id: Long) {
        while (true) {
            val current = table.value
            if (id !in current.waiting) return
            val next = Table(
                lastId = current.lastId,
                waiting = current.waiting - id,
                abandoned = (current.abandoned + id).takeLast(Limits.MAX_REMEMBERED_IDS),
                ended = current.ended,
            )
            if (table.compareAndSet(expect = current, update = next)) return
        }
    }

    fun end(reason: ByeReason) {
        while (true) {
            val current = table.value
            val next = Table(
                lastId = current.lastId,
                waiting = emptyMap(),
                abandoned = current.abandoned,
                ended = reason,
            )
            if (table.compareAndSet(expect = current, update = next)) {
                current.waiting.values.forEach { waiter -> waiter.answer.complete(Answer.Ended(reason)) }
                return
            }
        }
    }

    private fun take(id: Long): Waiter? {
        while (true) {
            val current = table.value
            val waiter = current.waiting[id] ?: return null
            val next = Table(
                lastId = current.lastId,
                waiting = current.waiting - id,
                abandoned = current.abandoned,
                ended = current.ended,
            )
            if (table.compareAndSet(expect = current, update = next)) return waiter
        }
    }

    private fun refusalOf(current: Table): CallFailure? {
        val closed = current.ended?.let(CallFailure::Closed)
        return closed ?: CallFailure.Busy.takeIf { current.waiting.size >= maxInFlight }
    }

    private fun problemOf(id: Long): CorrelationProblem {
        val current = table.value
        val unknown = CorrelationProblem.Unknown.takeIf { id > current.lastId }
        val late = CorrelationProblem.Late.takeIf { id in current.abandoned }
        return unknown ?: late ?: CorrelationProblem.Duplicate
    }

    private data class Table(
        val lastId: Long,
        val waiting: Map<Long, Waiter>,
        val abandoned: List<Long>,
        val ended: ByeReason?,
    ) {
        companion object {
            val EMPTY: Table = Table(lastId = 0L, waiting = emptyMap(), abandoned = emptyList(), ended = null)
        }
    }
}
