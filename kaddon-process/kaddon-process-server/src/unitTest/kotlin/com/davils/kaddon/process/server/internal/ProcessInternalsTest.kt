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

import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.archiveReader
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.Settings
import com.davils.kaddon.process.server.fixture.MapSettings
import com.davils.kaddon.process.server.fixture.processBench
import com.davils.knot.process.command
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

private val BILLING: AddonId = AddonId("com.acme.billing")

private const val CURRENCY: String = "currency"

private const val CLIENT: String = "client"

class ProcessInternalsTest : FunSpec({
    coroutineTestScope = true

    test("a race returns what finished first and cancels the rest") {
        val winner = race(
            { awaitCancellation() },
            {
                delay(1.seconds)
                "second"
            },
            { "third" },
        )
        winner shouldBe "third"
    }

    test("the placeholders of a missing launcher, command, address and verifier refuse to work") {
        shouldThrow<IllegalStateException> { MISSING_LAUNCHER.start(command(CLIENT) {}) }
        shouldThrow<IllegalStateException> { MISSING_LAUNCHER.run(command(CLIENT) {}) }
        shouldThrow<IllegalStateException> { MISSING_COMMAND.commandFor(BILLING) }
        shouldThrow<IllegalStateException> { MISSING_ADDRESSES.addressFor(BILLING) }
        processBench(testCoroutineScheduler) {
            val read = archiveReader().read(ArchiveSource.of(archiveOf()))
            val archive = checkNotNull(read.getOrNull()) { "Not read" }
            MISSING_VERIFIER.verify(archive) shouldBe Outcome.Failure(VerificationFailure.Unsigned)
        }
    }

    test("settings become the values the client is sent, within the limits of the protocol") {
        valuesOf(Settings.Empty) shouldBe emptyMap()
        valuesOf(MapSettings(mapOf(CURRENCY to "EUR"))) shouldBe mapOf(CURRENCY to "EUR")
        valuesOf(MapSettings(mapOf(CURRENCY to null))).shouldBeNull()
        valuesOf(MapSettings(mapOf(CURRENCY to "\uD800"))).shouldBeNull()
    }
})
