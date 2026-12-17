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

package com.davils.kaddon.remote

import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.fixture.checkEquality
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.MessageType
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private val channel: ChannelName = ChannelName("test.ticks")

private const val SIXTEEN_MEBIBYTES: Int = 16_777_216
private const val EIGHT_MEBIBYTES: Int = 8_388_608
private const val ONE_MEBIBYTE: Int = 1_048_576

class ValuesTest : FunSpec({
    context("the failures of the protocol") {
        test("compare by their fields and show them") {
            checkEquality(
                ProtocolFailure.FrameTooLarge(size = 5),
                ProtocolFailure.FrameTooLarge(size = 5),
                ProtocolFailure.FrameTooLarge(size = 6),
            )
            checkEquality(
                ProtocolFailure.Malformed(MalformedReason.Syntax, "a"),
                ProtocolFailure.Malformed(MalformedReason.Syntax, "a"),
                ProtocolFailure.Malformed(MalformedReason.Truncated, "a"),
                ProtocolFailure.Malformed(MalformedReason.Syntax, "b"),
            )
            checkEquality(
                ProtocolFailure.UnsupportedProtocol(protocol = 2),
                ProtocolFailure.UnsupportedProtocol(protocol = 2),
                ProtocolFailure.UnsupportedProtocol(protocol = 3),
            )
            checkEquality(
                ProtocolFailure.Unexpected(MessageType.Load),
                ProtocolFailure.Unexpected(MessageType.Load),
                ProtocolFailure.Unexpected(MessageType.Call),
            )
            checkEquality(
                ProtocolFailure.Correlation(CorrelationProblem.Late, 1),
                ProtocolFailure.Correlation(CorrelationProblem.Late, 1),
                ProtocolFailure.Correlation(CorrelationProblem.Unknown, 1),
                ProtocolFailure.Correlation(CorrelationProblem.Late, 2),
            )
            checkEquality(
                ProtocolFailure.Archive(ArchiveProblem.Gap),
                ProtocolFailure.Archive(ArchiveProblem.Gap),
                ProtocolFailure.Archive(ArchiveProblem.Duplicate),
            )
            checkEquality(
                ProtocolFailure.Overflow(channel),
                ProtocolFailure.Overflow(channel),
                ProtocolFailure.Overflow(ChannelName("test.other")),
            )
            checkEquality(
                ProtocolFailure.Closed(ByeReason.Failed),
                ProtocolFailure.Closed(ByeReason.Failed),
                ProtocolFailure.Closed(ByeReason.Requested),
            )
            listOf(
                ProtocolFailure.FrameTooLarge(size = 5),
                ProtocolFailure.Malformed(MalformedReason.Syntax, "Hello.token"),
                ProtocolFailure.UnsupportedProtocol(protocol = 2),
                ProtocolFailure.Unauthorized,
                ProtocolFailure.Unexpected(MessageType.Load),
                ProtocolFailure.Correlation(CorrelationProblem.Late, 1),
                ProtocolFailure.Archive(ArchiveProblem.Gap),
                ProtocolFailure.Overflow(channel),
                ProtocolFailure.TimedOut,
                ProtocolFailure.Closed(ByeReason.Failed),
            ).map(ProtocolFailure::toString) shouldBe listOf(
                "FrameTooLarge(size=5)",
                "Malformed(reason=Syntax, at=Hello.token)",
                "UnsupportedProtocol(protocol=2)",
                "Unauthorized",
                "Unexpected(type=Load)",
                "Correlation(problem=Late, id=1)",
                "Archive(problem=Gap)",
                "Overflow(channel=test.ticks)",
                "TimedOut",
                "Closed(reason=Failed)",
            )
        }
    }

    context("the events of a session") {
        test("compare by their fields and show them") {
            checkEquality(
                RemoteEvent.Opened(Role.Server),
                RemoteEvent.Opened(Role.Server),
                RemoteEvent.Opened(Role.Client),
            )
            checkEquality(
                RemoteEvent.Refused(Role.Server, ProtocolFailure.Unauthorized),
                RemoteEvent.Refused(Role.Server, ProtocolFailure.Unauthorized),
                RemoteEvent.Refused(Role.Client, ProtocolFailure.Unauthorized),
                RemoteEvent.Refused(Role.Server, ProtocolFailure.TimedOut),
            )
            checkEquality(
                RemoteEvent.Violated(Role.Server, ProtocolFailure.TimedOut, isClosing = true),
                RemoteEvent.Violated(Role.Server, ProtocolFailure.TimedOut, isClosing = true),
                RemoteEvent.Violated(Role.Client, ProtocolFailure.TimedOut, isClosing = true),
                RemoteEvent.Violated(Role.Server, ProtocolFailure.Unauthorized, isClosing = true),
                RemoteEvent.Violated(Role.Server, ProtocolFailure.TimedOut, isClosing = false),
            )
            checkEquality(
                RemoteEvent.Closed(Role.Server, ByeReason.Failed, isRemote = true),
                RemoteEvent.Closed(Role.Server, ByeReason.Failed, isRemote = true),
                RemoteEvent.Closed(Role.Client, ByeReason.Failed, isRemote = true),
                RemoteEvent.Closed(Role.Server, ByeReason.Requested, isRemote = true),
                RemoteEvent.Closed(Role.Server, ByeReason.Failed, isRemote = false),
            )
            RemoteEvent.Opened(Role.Server).toString() shouldBe "Opened(role=Server)"
            RemoteEvent.Refused(Role.Server, ProtocolFailure.Unauthorized).toString() shouldBe
                "Refused(role=Server, failure=Unauthorized)"
            RemoteEvent.Violated(Role.Client, ProtocolFailure.TimedOut, isClosing = false).toString() shouldBe
                "Violated(role=Client, failure=TimedOut, isClosing=false)"
            RemoteEvent.Closed(Role.Server, ByeReason.Failed, isRemote = true).toString() shouldBe
                "Closed(role=Server, reason=Failed, isRemote=true)"
            RemoteEvent.TOPIC.name.toString() shouldBe "kaddon.remote"
        }
    }

    context("the codes and limits") {
        test("keep their values") {
            ViolationCodes.INVALID_LIMIT.value shouldBe "kaddon.remote.invalid-limit"
            ViolationCodes.INVALID_TIMEOUT.value shouldBe "kaddon.remote.invalid-timeout"
            Protocol.VERSION shouldBe 1
            Limits.MAX_FRAME_BYTES shouldBe SIXTEEN_MEBIBYTES
            Limits.MAX_PAYLOAD_BYTES shouldBe EIGHT_MEBIBYTES
            Limits.MAX_PART_BYTES shouldBe ONE_MEBIBYTE
        }
    }
})
