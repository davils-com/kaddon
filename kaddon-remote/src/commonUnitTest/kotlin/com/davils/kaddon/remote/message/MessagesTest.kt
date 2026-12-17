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

package com.davils.kaddon.remote.message

import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.fixture.checkEquality
import com.davils.kaddon.remote.fixture.filled
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.kheck.LogLevel
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlinx.io.bytestring.ByteString

private const val LONE_SURROGATE: String = "\uD800"

private val channel: ChannelName = ChannelName("billing.invoices")
private val other: ChannelName = ChannelName("billing.refunds")
private val digest: ByteString = filled(Limits.DIGEST_BYTES)
private val version: SemanticVersion = SemanticVersion(major = 1, minor = 2, patch = 3)

class MessagesTest : FunSpec({
    context("the ids on the wire") {
        test("are unique within every closed set") {
            MessageType.entries.map(MessageType::id) shouldBe (1..MessageType.entries.size).toList()
            ByeReason.entries.map(ByeReason::id).shouldBeUnique()
            FaultCode.entries.map(FaultCode::id).shouldBeUnique()
        }

        test("name the type of every message") {
            Hello(protocol = 1, token = filled(size = 1)).type shouldBe MessageType.Hello
            Ready(protocol = 1, version = version).type shouldBe MessageType.Ready
            Load(part = 0, total = 1, digest = digest, bytes = filled(size = 1)).type shouldBe MessageType.Load
            Settings(emptyMap()).type shouldBe MessageType.Settings
            Start.type shouldBe MessageType.Start
            Started.type shouldBe MessageType.Started
            Stop.type shouldBe MessageType.Stop
            Stopped.type shouldBe MessageType.Stopped
            Health(id = 1).type shouldBe MessageType.Health
            HealthReply(id = 1, status = HealthStatus.Up).type shouldBe MessageType.HealthReply
            Call(id = 1, channel = channel, payload = filled(size = 0)).type shouldBe MessageType.Call
            Reply(id = 1, payload = filled(size = 0)).type shouldBe MessageType.Reply
            Fault(id = 1, code = FaultCode.Busy).type shouldBe MessageType.Fault
            Notify(channel = channel, payload = filled(size = 0)).type shouldBe MessageType.Notify
            Log(level = LogLevel.Info, logger = "a", message = "", fields = emptyMap()).type shouldBe MessageType.Log
            Bye(ByeReason.Requested).type shouldBe MessageType.Bye
        }
    }

    context("the limits of a message") {
        test("refuse a handshake out of range") {
            shouldThrow<IllegalArgumentException> { Hello(protocol = -1, token = filled(size = 1)) }
            shouldThrow<IllegalArgumentException> { Hello(protocol = 1, token = filled(size = 0)) }
            shouldThrow<IllegalArgumentException> { Hello(protocol = 1, token = filled(Limits.MAX_TOKEN_BYTES + 1)) }
            shouldThrow<IllegalArgumentException> {
                Hello(protocol = Limits.MAX_PROTOCOL + 1, token = filled(size = 1))
            }
            shouldThrow<IllegalArgumentException> { Ready(protocol = Limits.MAX_PROTOCOL + 1, version = version) }
            shouldThrow<IllegalArgumentException> { Ready(protocol = -1, version = version) }
            val long = SemanticVersion(major = 1, preRelease = listOf("a".repeat(Limits.MAX_VERSION_LENGTH - 5)))
            shouldThrow<IllegalArgumentException> { Ready(protocol = 1, version = long) }
        }

        test("refuse a part of an archive out of range") {
            shouldThrow<IllegalArgumentException> {
                Load(part = 0, total = 0, digest = digest, bytes = filled(size = 1))
            }
            shouldThrow<IllegalArgumentException> {
                Load(part = 0, total = Limits.MAX_PARTS + 1, digest = digest, bytes = filled(size = 1))
            }
            shouldThrow<IllegalArgumentException> {
                Load(part = 1, total = 1, digest = digest, bytes = filled(size = 1))
            }
            shouldThrow<IllegalArgumentException> {
                Load(
                    part = -1,
                    total = 1,
                    digest = digest,
                    bytes = filled(size = 1),
                )
            }
            shouldThrow<IllegalArgumentException> {
                Load(
                    part = 0,
                    total = 1,
                    digest = filled(size = 1),
                    bytes = filled(size = 1),
                )
            }
            shouldThrow<IllegalArgumentException> {
                Load(part = 0, total = 1, digest = digest, bytes = filled(size = 0))
            }
            shouldThrow<IllegalArgumentException> {
                Load(part = 0, total = 1, digest = digest, bytes = filled(Limits.MAX_PART_BYTES + 1))
            }
        }

        test("refuse settings out of range") {
            val many = (0..Limits.MAX_SETTINGS).associate { index -> "k$index" to "v" }
            shouldThrow<IllegalArgumentException> { Settings(many) }
            shouldThrow<IllegalArgumentException> { Settings(mapOf("" to "v")) }
            shouldThrow<IllegalArgumentException> { Settings(mapOf("k" to LONE_SURROGATE)) }
            shouldThrow<IllegalArgumentException> {
                Settings(mapOf("k".repeat(Limits.MAX_SETTING_KEY_LENGTH + 1) to ""))
            }
        }

        test("refuse an id that is not positive and a payload beyond the limit") {
            val large = filled(Limits.MAX_PAYLOAD_BYTES + 1)
            shouldThrow<IllegalArgumentException> { Health(id = 0) }
            shouldThrow<IllegalArgumentException> { HealthReply(id = 0, status = HealthStatus.Up) }
            shouldThrow<IllegalArgumentException> { Call(id = 0, channel = channel, payload = filled(size = 0)) }
            shouldThrow<IllegalArgumentException> { Call(id = 1, channel = channel, payload = large) }
            shouldThrow<IllegalArgumentException> { Reply(id = -1, payload = filled(size = 0)) }
            shouldThrow<IllegalArgumentException> { Reply(id = 1, payload = large) }
            shouldThrow<IllegalArgumentException> { Fault(id = 0, code = FaultCode.Failed) }
            shouldThrow<IllegalArgumentException> { Notify(channel = channel, payload = large) }
        }

        test("refuse a log record out of range") {
            shouldThrow<IllegalArgumentException> {
                Log(
                    level = LogLevel.Off,
                    logger = "a",
                    message = "",
                    fields = emptyMap(),
                )
            }
            shouldThrow<IllegalArgumentException> {
                Log(
                    level = LogLevel.Info,
                    logger = "",
                    message = "",
                    fields = emptyMap(),
                )
            }
            shouldThrow<IllegalArgumentException> {
                Log(level = LogLevel.Info, logger = "a", message = LONE_SURROGATE, fields = emptyMap())
            }
            val many = (0..Limits.MAX_LOG_FIELDS).associate { index -> "f$index" to "v" }
            shouldThrow<IllegalArgumentException> {
                Log(
                    level = LogLevel.Info,
                    logger = "a",
                    message = "",
                    fields = many,
                )
            }
            shouldThrow<IllegalArgumentException> {
                Log(
                    level = LogLevel.Info,
                    logger = "a",
                    message = "",
                    fields = mapOf("f" to "v".repeat(Limits.MAX_LOG_FIELD_VALUE_LENGTH + 1)),
                )
            }
        }
    }

    context("the values of a message") {
        test("compare by every field") {
            checkEquality(
                Hello(protocol = 1, token = filled(size = 2)),
                Hello(protocol = 1, token = filled(size = 2)),
                Hello(protocol = 2, token = filled(size = 2)),
                Hello(protocol = 1, token = filled(size = 3)),
            )
            checkEquality(
                Ready(protocol = 1, version = version),
                Ready(protocol = 1, version = version),
                Ready(protocol = 2, version = version),
                Ready(protocol = 1, version = SemanticVersion(major = 1, minor = 2, patch = 4)),
            )
            checkEquality(
                Load(part = 0, total = 2, digest = digest, bytes = filled(size = 1)),
                Load(part = 0, total = 2, digest = digest, bytes = filled(size = 1)),
                Load(part = 1, total = 2, digest = digest, bytes = filled(size = 1)),
                Load(part = 0, total = 3, digest = digest, bytes = filled(size = 1)),
                Load(part = 0, total = 2, digest = filled(Limits.DIGEST_BYTES, value = 2), bytes = filled(size = 1)),
                Load(part = 0, total = 2, digest = digest, bytes = filled(size = 2)),
            )
            checkEquality(Settings(mapOf("a" to "b")), Settings(mapOf("a" to "b")), Settings(mapOf("a" to "c")))
            checkEquality(Health(id = 1), Health(id = 1), Health(id = 2))
            checkEquality(
                HealthReply(1, HealthStatus.Up),
                HealthReply(1, HealthStatus.Up),
                HealthReply(2, HealthStatus.Up),
                HealthReply(1, HealthStatus.Down),
            )
            checkEquality(
                Call(1, channel, filled(size = 1)),
                Call(1, channel, filled(size = 1)),
                Call(2, channel, filled(size = 1)),
                Call(1, other, filled(size = 1)),
                Call(1, channel, filled(size = 2)),
            )
            checkEquality(
                Reply(1, filled(size = 1)),
                Reply(1, filled(size = 1)),
                Reply(2, filled(size = 1)),
                Reply(1, filled(size = 2)),
            )
            checkEquality(
                Fault(1, FaultCode.Busy),
                Fault(1, FaultCode.Busy),
                Fault(2, FaultCode.Busy),
                Fault(1, FaultCode.Failed),
            )
            checkEquality(
                Notify(channel, filled(size = 1)),
                Notify(channel, filled(size = 1)),
                Notify(other, filled(size = 1)),
                Notify(channel, filled(size = 2)),
            )
            checkEquality(
                Log(level = LogLevel.Info, logger = "a", message = "m", fields = mapOf("f" to "v")),
                Log(level = LogLevel.Info, logger = "a", message = "m", fields = mapOf("f" to "v")),
                Log(level = LogLevel.Warn, logger = "a", message = "m", fields = mapOf("f" to "v")),
                Log(level = LogLevel.Info, logger = "b", message = "m", fields = mapOf("f" to "v")),
                Log(level = LogLevel.Info, logger = "a", message = "n", fields = mapOf("f" to "v")),
                Log(level = LogLevel.Info, logger = "a", message = "m", fields = mapOf("f" to "w")),
            )
            checkEquality(Bye(ByeReason.Requested), Bye(ByeReason.Requested), Bye(ByeReason.Failed))
        }

        test("show ids, names and sizes but never a token, a setting, a payload or the text of a record") {
            Hello(protocol = 1, token = filled(size = 32)).toString() shouldBe "Hello(protocol=1, token=32 bytes)"
            Ready(protocol = 1, version = version).toString() shouldBe "Ready(protocol=1, version=1.2.3)"
            Load(part = 0, total = 2, digest = digest, bytes = filled(size = 3)).toString() shouldBe
                "Load(part=0, total=2, bytes=3)"
            val settings = Settings(mapOf("password" to "hunter2")).toString()
            settings shouldBe "Settings(1 settings)"
            settings shouldNotContain "hunter2"
            Start.toString() shouldBe "Start"
            Started.toString() shouldBe "Started"
            Stop.toString() shouldBe "Stop"
            Stopped.toString() shouldBe "Stopped"
            Health(id = 3).toString() shouldBe "Health(id=3)"
            HealthReply(id = 3, status = HealthStatus.Degraded).toString() shouldBe "HealthReply(id=3, status=Degraded)"
            Call(id = 3, channel = channel, payload = filled(size = 4)).toString() shouldBe
                "Call(id=3, channel=billing.invoices, payload=4 bytes)"
            Reply(id = 3, payload = filled(size = 4)).toString() shouldBe "Reply(id=3, payload=4 bytes)"
            Fault(id = 3, code = FaultCode.Busy).toString() shouldBe "Fault(id=3, code=Busy)"
            Notify(channel = channel, payload = filled(size = 4)).toString() shouldBe
                "Notify(channel=billing.invoices, payload=4 bytes)"
            val log = Log(level = LogLevel.Info, logger = "app\nforged", message = "secret", fields = mapOf("k" to "v"))
                .toString()
            log shouldNotContain "secret"
            log shouldNotContain "\n"
            Bye(ByeReason.TimedOut).toString() shouldBe "Bye(reason=TimedOut)"
        }

        test("keep copies of the maps they were given") {
            val values = mutableMapOf("a" to "b")
            val settings = Settings(values)
            val fields = mutableMapOf("f" to "v")
            val log = Log(level = LogLevel.Info, logger = "a", message = "", fields = fields)
            values["a"] = "c"
            fields["f"] = "w"
            settings.values shouldBe mapOf("a" to "b")
            log.fields shouldBe mapOf("f" to "v")
        }
    }
})
