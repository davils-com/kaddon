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

package com.davils.kaddon.process.server

import com.davils.kaddon.archive.ArchiveFailure
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.core.LoadFailure
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.session.CallFailure
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.time.Duration.Companion.minutes

private val BILLING: AddonId = AddonId("com.acme.billing")

private const val DEFAULT_RESTARTS: Int = 5

private fun <T : Any> T.shouldEqualOnly(same: T, other: T) {
    this shouldBe same
    hashCode() shouldBe same.hashCode()
    this shouldNotBe other
    val any: Any = this
    any shouldNotBe "other"
}

class ProcessValuesTest : FunSpec({
    test("process failures compare by their values and show them") {
        ProcessFailure.Exited(1).shouldEqualOnly(same = ProcessFailure.Exited(1), other = ProcessFailure.Exited(2))
        ProcessFailure.Exited(null).shouldEqualOnly(
            same = ProcessFailure.Exited(null),
            other = ProcessFailure.Exited(2),
        )
        ProcessFailure.Refused(ProtocolFailure.Unauthorized).shouldEqualOnly(
            same = ProcessFailure.Refused(ProtocolFailure.Unauthorized),
            other = ProcessFailure.Refused(ProtocolFailure.TimedOut),
        )
        ProcessFailure.Rejected(CallFailure.TimedOut).shouldEqualOnly(
            same = ProcessFailure.Rejected(CallFailure.TimedOut),
            other = ProcessFailure.Rejected(CallFailure.Busy),
        )
        ProcessFailure.Disconnected(ByeReason.Failed).shouldEqualOnly(
            same = ProcessFailure.Disconnected(ByeReason.Failed),
            other = ProcessFailure.Disconnected(ByeReason.Requested),
        )
        listOf(
            ProcessFailure.Unreachable,
            ProcessFailure.NotConnected,
            ProcessFailure.Exited(1),
            ProcessFailure.Exited(null),
            ProcessFailure.Refused(ProtocolFailure.Unauthorized),
            ProcessFailure.Rejected(CallFailure.TimedOut),
            ProcessFailure.Disconnected(ByeReason.Failed),
            ProcessFailure.Unresponsive,
        ).map(ProcessFailure::toString) shouldBe listOf(
            "Unreachable",
            "NotConnected",
            "Exited(exitCode=1)",
            "Exited(exitCode=none)",
            "Refused(failure=Unauthorized)",
            "Rejected(failure=TimedOut)",
            "Disconnected(reason=Failed)",
            "Unresponsive",
        )
    }

    test("load failures compare by their values and show them") {
        val unreadable = ProcessLoadFailure.Unreadable(ArchiveFailure.Malformed)
        unreadable.shouldEqualOnly(
            same = ProcessLoadFailure.Unreadable(ArchiveFailure.Malformed),
            other = ProcessLoadFailure.Busy,
        )
        val unverified = ProcessLoadFailure.Unverified(VerificationFailure.Unsigned)
        unverified.shouldEqualOnly(
            same = ProcessLoadFailure.Unverified(VerificationFailure.Unsigned),
            other = ProcessLoadFailure.Busy,
        )
        val notStarted = ProcessLoadFailure.NotStarted(ProcessFailure.Unreachable)
        notStarted.shouldEqualOnly(
            same = ProcessLoadFailure.NotStarted(ProcessFailure.Unreachable),
            other = ProcessLoadFailure.Busy,
        )
        val notLoaded = ProcessLoadFailure.NotLoaded(LoadFailure.NotRunning)
        notLoaded.shouldEqualOnly(
            same = ProcessLoadFailure.NotLoaded(LoadFailure.NotRunning),
            other = ProcessLoadFailure.Busy,
        )
        listOf(
            unreadable,
            unverified,
            ProcessLoadFailure.InvalidSettings,
            ProcessLoadFailure.Busy,
            notStarted,
            notLoaded,
        ).map(ProcessLoadFailure::toString) shouldBe listOf(
            "Unreadable(failure=Malformed)",
            "Unverified(failure=Unsigned)",
            "InvalidSettings",
            "Busy",
            "NotStarted(failure=Unreachable)",
            "NotLoaded(failure=${LoadFailure.NotRunning})",
        )
    }

    test("process events compare by their values and show them") {
        val started = ProcessEvent.Started(addon = BILLING, restarts = 1)
        started.shouldEqualOnly(same = ProcessEvent.Started(BILLING, 1), other = ProcessEvent.Started(BILLING, 2))
        val lost = ProcessEvent.Lost(addon = BILLING, failure = ProcessFailure.Unresponsive)
        lost.shouldEqualOnly(same = ProcessEvent.Lost(BILLING, ProcessFailure.Unresponsive), other = started)
        val gaveUp = ProcessEvent.GaveUp(addon = BILLING, failure = ProcessFailure.Unresponsive)
        gaveUp.shouldEqualOnly(same = ProcessEvent.GaveUp(BILLING, ProcessFailure.Unresponsive), other = lost)
        val other = AddonId("com.acme.other")
        started shouldNotBe ProcessEvent.Started(other, 1)
        lost shouldNotBe ProcessEvent.Lost(other, ProcessFailure.Unresponsive)
        lost shouldNotBe ProcessEvent.Lost(BILLING, ProcessFailure.Unreachable)
        gaveUp shouldNotBe ProcessEvent.GaveUp(other, ProcessFailure.Unresponsive)
        gaveUp shouldNotBe ProcessEvent.GaveUp(BILLING, ProcessFailure.Unreachable)
        listOf(started, lost, gaveUp).map(ProcessEvent::toString) shouldBe listOf(
            "Started(addon=com.acme.billing, restarts=1)",
            "Lost(addon=com.acme.billing, failure=Unresponsive)",
            "GaveUp(addon=com.acme.billing, failure=Unresponsive)",
        )
        ProcessEvent.TOPIC.name.toString() shouldBe "kaddon.process.server"
    }

    test("timeouts compare by their values and show them") {
        val longer = TimeoutsBuilder()
        longer.call = 1.minutes
        Timeouts.DEFAULT.shouldEqualOnly(same = Timeouts.DEFAULT, other = longer.build())
        Timeouts.DEFAULT.toString() shouldBe
            "Timeouts(handshake=30s, start=1m, call=30s, stop=10s, heartbeat=5s, health=5s)"
    }

    test("a lost process carries its failure and no message of the process") {
        val failure = ProcessFailedException(ProcessFailure.Unresponsive)
        failure.failure shouldBe ProcessFailure.Unresponsive
        failure.message shouldBe "The process of an addon was lost"
    }

    test("the restart policy never restarts without restarts and refuses more than its limit") {
        RestartPolicy.NEVER.restarting(ProcessFailure.Unresponsive) { ProcessFailure.Unreachable } shouldBe
            ProcessFailure.Unresponsive
        RestartPolicy.DEFAULT_MAX_RESTARTS shouldBe DEFAULT_RESTARTS
        RestartPolicy.DEFAULT_MAXIMUM shouldNotBe RestartPolicy.DEFAULT_INITIAL
        RemoteState.entries.map(RemoteState::name) shouldBe listOf("Running", "Restarting", "Stopped", "Failed")
        ViolationCodes.INVALID_TIMEOUT.value shouldBe "kaddon.process.server.invalid-timeout"
    }
})
