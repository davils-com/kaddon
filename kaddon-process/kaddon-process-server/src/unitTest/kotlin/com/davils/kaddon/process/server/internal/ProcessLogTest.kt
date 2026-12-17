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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.process.server.ProcessFailure
import com.davils.kaddon.process.server.fixture.FailingLogger
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.record.LogValue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private val BILLING: AddonId = AddonId("com.acme.billing")

class ProcessLogTest : FunSpec({
    test("logs starts, losses, give-ups, output counts and forwarded records as constant messages") {
        val logger = RecordingLogger()
        val log = ProcessLog(logger)
        log.started(addon = BILLING, restarts = 1)
        log.lost(addon = BILLING, failure = ProcessFailure.Unresponsive)
        log.gaveUp(addon = BILLING, failure = ProcessFailure.Unresponsive)
        log.wrote(addon = BILLING, output = 0, error = 0)
        log.wrote(addon = BILLING, output = 3, error = 2)
        log.forwarded(
            addon = BILLING,
            record = Log(
                level = LogLevel.Warn,
                logger = "client",
                message = "\u001b[31mred",
                fields = mapOf("a" to "b"),
            ),
        )
        val records = logger.records
        records.map { record -> record.level to record.message } shouldBe listOf(
            LogLevel.Info to "The process of an addon started",
            LogLevel.Warn to "The process of an addon was lost",
            LogLevel.Error to "The process of an addon was given up",
            LogLevel.Info to "The process of an addon wrote to its standard streams",
            LogLevel.Warn to "The process of an addon logged a record",
        )
        val forwarded = logger.records.last()
        forwarded.logger.value shouldBe "kaddon.process.server"
        forwarded.fields["fields"] shouldBe LogValue.Integer(1L)
        val message = forwarded.fields.getValue("message")
        message.toString().contains('\u001b') shouldBe false
    }

    test("logs nothing through a logger that fails or is off") {
        ProcessLog(FailingLogger(isNaming = true)).started(addon = BILLING, restarts = 0)
        ProcessLog(FailingLogger(isNaming = false)).started(addon = BILLING, restarts = 0)
        ProcessLog(Logger.None).started(addon = BILLING, restarts = 0)
    }
})
