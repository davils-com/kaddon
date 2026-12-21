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

package com.davils.kaddon.core

import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.HOST_NAME
import com.davils.kaddon.core.fixture.ThrowingLogger
import com.davils.kaddon.core.fixture.withScope
import com.davils.kaddon.testing.LoggedRecord
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.testHost
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.LoggerName
import com.davils.kore.kheck.info
import com.davils.kore.kheck.record.LogValue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private const val GREETER: String = "test.greeter"
private const val CRASHING: String = "test.crashing"
private const val GREETED: String = "A greeting was sent"
private const val POLLS: Int = 200

private val hostLogger: LoggerName = LoggerName.ROOT.child("kaddon.host")

private val Greeter = createAddon<Unit>(id = GREETER) { start { logger.info { GREETED } } }

private fun crashing(launched: CompletableDeferred<Unit>) = createAddon<String>(id = CRASHING) {
    start { CRASHING }
    started {
        scope.launch {
            launched.complete(Unit)
            error("lost the connection")
        }
    }
}

private fun RecordingLogger.ofHost(): List<LoggedRecord> = records.filter { record -> record.logger == hostLogger }

private suspend fun RecordingLogger.awaitMessage(message: String): LoggedRecord? {
    repeat(POLLS) {
        val found = ofHost().firstOrNull { record -> record.message == message }
        if (found != null) return found
        delay(10.milliseconds)
    }
    return null
}

class HostLoggingTest : FunSpec({
    context("a host with a logger") {
        test("logs its start and its stop with its name") {
            withScope { scope ->
                val logger = RecordingLogger()
                val host = testHost(scope) {
                    this.logger = logger
                    install(Greeter)
                }
                host.start()
                host.stop()
                val records = logger.ofHost().filter { record -> record.level == LogLevel.Info }
                records.map { record -> record.message } shouldBe listOf(
                    "The host started",
                    "The host is stopping",
                    "The host stopped",
                )
                records.first().fields["host"] shouldBe LogValue.Text(HOST_NAME)
                records.first().fields["addons"] shouldBe LogValue.Integer(1L)
                val debug = logger.ofHost().filter { record -> record.level == LogLevel.Debug }
                debug.map { record -> record.message } shouldBe listOf("An addon started", "An addon stopped")
                debug.first().fields["addon"] shouldBe LogValue.Text(GREETER)
            }
        }

        test("hands every addon a logger of its own") {
            withScope { scope ->
                val logger = RecordingLogger()
                val host = testHost(scope) {
                    this.logger = logger
                    install(Greeter)
                }
                host.start()
                val greeted = logger.records.single { record -> record.message == GREETED }
                greeted.logger shouldBe LoggerName.ROOT.child("kaddon.addon").child(GREETER)
                host.stop()
            }
        }

        test("logs a failed start as an error") {
            withScope { scope ->
                val logger = RecordingLogger()
                val failing = createAddon<String>(id = "test.failing") { start { error("secret value") } }
                val host = testHost(scope) {
                    this.logger = logger
                    install(failing)
                }
                host.start()
                val failed = logger.ofHost().single { record -> record.level == LogLevel.Error }
                failed.message shouldBe "The host failed to start"
                val shown = "AddonFailed(addon=test.failing, cause=IllegalStateException)"
                failed.fields["failure"] shouldBe LogValue.Text(shown)
                val shownFields = logger.records.map { record -> record.fields.toString() }
                shownFields.none { fields -> "secret" in fields } shouldBe true
                host.stop()
            }
        }

        test("logs a failure of an addon while the host runs as an error") {
            withScope { scope ->
                val logger = RecordingLogger()
                val launched = CompletableDeferred<Unit>()
                val host = testHost(scope) {
                    this.logger = logger
                    install(crashing(launched))
                }
                host.start()
                launched.await()
                val failed = checkNotNull(logger.awaitMessage("A coroutine of an addon failed"))
                failed.level shouldBe LogLevel.Error
                failed.fields["addon"] shouldBe LogValue.Text(CRASHING)
                failed.fields["cause"] shouldBe LogValue.Text("IllegalStateException")
                host.stop()
            }
        }
    }

    context("a logger that fails") {
        test("never stops the host") {
            withScope { scope ->
                val host = testHost(scope) {
                    logger = ThrowingLogger()
                    install(Greeter)
                }
                host.start() shouldBe Outcome.Success(HostOutcome.Running)
                host.stop()
                host.state.value shouldBe HostState.Stopped
            }
        }
    }
})
