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

package com.davils.kaddon.remote.session

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.channel.CodecFailure
import com.davils.kaddon.remote.fixture.checkEquality
import com.davils.kaddon.remote.fixture.filled
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.FaultCode
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class SessionValuesTest : FunSpec({
    context("the states and failures of a session") {
        test("compare by their fields and show them") {
            checkEquality(
                SessionState.Closed(ByeReason.Requested, isRemote = true),
                SessionState.Closed(ByeReason.Requested, isRemote = true),
                SessionState.Closed(ByeReason.Failed, isRemote = true),
                SessionState.Closed(ByeReason.Requested, isRemote = false),
            )
            SessionState.Opening.toString() shouldBe "Opening"
            SessionState.Open.toString() shouldBe "Open"
            SessionState.Closed(ByeReason.Requested, isRemote = true).toString() shouldBe
                "Closed(reason=Requested, isRemote=true)"
            checkEquality(
                CallFailure.Faulted(FaultCode.Busy),
                CallFailure.Faulted(FaultCode.Busy),
                CallFailure.Faulted(FaultCode.Failed),
                CallFailure.Busy,
            )
            checkEquality(
                CallFailure.Malformed(CodecFailure.TooLarge),
                CallFailure.Malformed(CodecFailure.TooLarge),
                CallFailure.Malformed(CodecFailure.Malformed),
            )
            checkEquality(
                CallFailure.Closed(ByeReason.Failed),
                CallFailure.Closed(ByeReason.Failed),
                CallFailure.Closed(ByeReason.Requested),
            )
            listOf(
                CallFailure.NotOpen,
                CallFailure.Busy,
                CallFailure.TimedOut,
                CallFailure.TooLarge,
                CallFailure.Faulted(FaultCode.Busy),
                CallFailure.Malformed(CodecFailure.TooLarge),
                CallFailure.Closed(ByeReason.Failed),
            ).map(CallFailure::toString) shouldBe listOf(
                "NotOpen",
                "Busy",
                "TimedOut",
                "TooLarge",
                "Faulted(code=Busy)",
                "Malformed(failure=TooLarge)",
                "Closed(reason=Failed)",
            )
        }
    }

    context("a received archive") {
        test("compares by its bytes and digest and shows only its size and digest") {
            val digest = filled(size = 32, value = 0xAB)
            checkEquality(
                ReceivedArchive(bytes = filled(size = 3), digest = digest),
                ReceivedArchive(bytes = filled(size = 3), digest = digest),
                ReceivedArchive(bytes = filled(size = 4), digest = digest),
                ReceivedArchive(bytes = filled(size = 3), digest = filled(size = 32)),
            )
            ReceivedArchive(bytes = filled(size = 3), digest = digest).toString() shouldBe
                "ReceivedArchive(bytes=3, digest=sha256:${"ab".repeat(n = Limits.DIGEST_BYTES)})"
        }
    }
})
