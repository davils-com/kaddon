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

package com.davils.kaddon.process.client.internal

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.message.Log
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.LoggerName
import com.davils.kore.kheck.log
import com.davils.kore.kheck.record.LogEvent
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.channels.Channel
import com.davils.kore.kheck.Limits as KheckLimits

class ForwardingLoggerTest : FunSpec({
    test("forwards records from its threshold on as remote log records within their limits") {
        val records = Channel<Log>(capacity = Channel.UNLIMITED)
        val logger = ForwardingLogger(name = LoggerName.ROOT, threshold = LogLevel.Info, records = records)
        logger.isEnabled(LogLevel.Debug) shouldBe false
        logger.log(LogLevel.Debug) { "hidden" }
        logger.emit(LogLevel.Debug, LogEvent("hidden"))
        logger.log(LogLevel.Warn) {
            repeat(Limits.MAX_LOG_FIELDS + 1) { index -> field(name = "field$index", value = index.toLong()) }
            field(name = "n".repeat(Limits.MAX_LOG_FIELD_NAME_LENGTH + 1), value = "v")
            "m".repeat(Limits.MAX_LOG_MESSAGE_LENGTH + 1)
        }
        val record = records.receive()
        record.level shouldBe LogLevel.Warn
        record.logger shouldBe "client"
        record.message.length shouldBe Limits.MAX_LOG_MESSAGE_LENGTH
        record.fields.size shouldBe Limits.MAX_LOG_FIELDS
        records.tryReceive().getOrNull() shouldBe null
        logger.toString() shouldBe "ForwardingLogger(, Info)"
    }

    test("names its children below itself and stays itself for a name it cannot take") {
        val records = Channel<Log>(capacity = Channel.UNLIMITED)
        val logger = ForwardingLogger(name = LoggerName.ROOT, threshold = LogLevel.Trace, records = records)
        val child = logger.child("kaddon").child("loader")
        child.log(LogLevel.Info) {
            field(name = "value", value = "v".repeat(Limits.MAX_LOG_FIELD_VALUE_LENGTH + 1))
            "loaded"
        }
        val record = records.receive()
        record.logger shouldBe "kaddon.loader"
        record.fields.getValue("value").length shouldBe Limits.MAX_LOG_FIELD_VALUE_LENGTH
        logger.child("n".repeat(KheckLimits.MAX_NAME_LENGTH + 1)) shouldBe logger
    }

    test("drops a record that is no valid remote log record") {
        val records = Channel<Log>(capacity = Channel.UNLIMITED)
        val logger = ForwardingLogger(name = LoggerName.ROOT, threshold = LogLevel.Trace, records = records)
        logger.log(LogLevel.Info) { "a\uD800b" }
        records.tryReceive().getOrNull() shouldBe null
    }
})
