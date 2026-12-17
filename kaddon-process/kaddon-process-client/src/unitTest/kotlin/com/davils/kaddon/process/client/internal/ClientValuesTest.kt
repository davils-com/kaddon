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

import com.davils.kaddon.process.client.ClientConfiguration
import com.davils.kaddon.process.client.fixture.FixtureConfiguration
import com.davils.kaddon.process.client.fixture.ThrowingLogger
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kore.kheck.Logger
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private const val GREETING: String = "greeting"
private const val FAILURE: String = "NotLoaded"

class ClientValuesTest : FunSpec({
    test("cuts text at its limit without splitting a surrogate pair") {
        bounded(text = "short", maxLength = 8) shouldBe "short"
        bounded(text = "abcdef", maxLength = 4) shouldBe "abcd"
        bounded(text = "ab😀cd", maxLength = 3) shouldBe "ab"
    }

    test("serves settings from a map without showing them") {
        val settings = MapSettings(mapOf(GREETING to "secret"))
        settings.keys shouldBe setOf(GREETING)
        settings.value(GREETING) shouldBe "secret"
        settings.value("missing").shouldBeNull()
        settings.toString() shouldBe "MapSettings(1)"
    }

    test("takes the one configuration it finds, the default without one and none when several or a failure") {
        val fixture = FixtureConfiguration()
        configurationOf { emptyList() } shouldBe ClientConfiguration.Default
        configurationOf { listOf(fixture) } shouldBe fixture
        configurationOf { listOf(fixture, ClientConfiguration.Default) }.shouldBeNull()
        configurationOf { error("failed") }.shouldBeNull()
    }

    test("logs that the addon did not start at error, and nothing through a logger that fails or is off") {
        val logger = RecordingLogger()
        ClientLog(logger).notStarted(FAILURE)
        val record = logger.records.single()
        record.message shouldBe "The client did not start its addon"
        record.logger.value shouldBe "kaddon.process.client"
        ClientLog(ThrowingLogger(isNaming = true)).notStarted(FAILURE)
        ClientLog(ThrowingLogger(isNaming = false)).notStarted(FAILURE)
        ClientLog(Logger.None).notStarted(FAILURE)
        logger.records.size shouldBe 1
    }
})
