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
import com.davils.kaddon.remote.message.Reply
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.ByteString

private const val CALLS: Int = 3

private val reply: Reply = Reply(id = 1, payload = ByteString())

class PendingTest : FunSpec({
    context("the ids of waiting calls") {
        test("increase from one") {
            val pending = Pending(maxInFlight = CALLS)
            List(CALLS) { checkNotNull(pending.open().getOrNull()).id } shouldBe (1L..CALLS).toList()
        }

        test("stay within the limit of calls in flight") {
            val pending = Pending(maxInFlight = 1)
            val waiter = checkNotNull(pending.open().getOrNull())
            pending.open() shouldBe Outcome.Failure(CallFailure.Busy)
            pending.abandon(waiter.id)
            pending.open().getOrNull()?.id shouldBe 2L
        }
    }

    context("settling a reply") {
        test("hands the reply to the waiting call once") {
            val pending = Pending(maxInFlight = 2)
            val waiter = checkNotNull(pending.open().getOrNull())
            pending.settle(waiter.id, reply) shouldBe null
            waiter.answer.await() shouldBe Answer.Received(reply)
            pending.settle(waiter.id, reply) shouldBe ProtocolFailure.Correlation(CorrelationProblem.Duplicate, 1)
        }

        test("tells a reply to an id never given out from a reply that came too late") {
            val pending = Pending(maxInFlight = 2)
            val waiter = checkNotNull(pending.open().getOrNull())
            pending.settle(2, reply) shouldBe ProtocolFailure.Correlation(CorrelationProblem.Unknown, 2)
            pending.abandon(waiter.id)
            pending.abandon(waiter.id)
            pending.settle(waiter.id, reply) shouldBe ProtocolFailure.Correlation(CorrelationProblem.Late, 1)
        }

        test("remembers a bounded number of abandoned ids") {
            val pending = Pending(maxInFlight = 1)
            repeat(Limits.MAX_REMEMBERED_IDS + 1) { pending.abandon(checkNotNull(pending.open().getOrNull()).id) }
            pending.settle(1, reply) shouldBe ProtocolFailure.Correlation(CorrelationProblem.Duplicate, 1)
            pending.settle(2, reply) shouldBe ProtocolFailure.Correlation(CorrelationProblem.Late, 2)
        }
    }

    context("ending") {
        test("ends every waiting call and refuses new ones") {
            val pending = Pending(maxInFlight = 2)
            val waiter = checkNotNull(pending.open().getOrNull())
            pending.end(ByeReason.Violation)
            waiter.answer.await() shouldBe Answer.Ended(ByeReason.Violation)
            pending.open() shouldBe Outcome.Failure(CallFailure.Closed(ByeReason.Violation))
        }
    }
})
