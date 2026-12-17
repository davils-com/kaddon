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

import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.core.addon.Settings
import com.davils.kaddon.process.server.fixture.BrokenLauncher
import com.davils.kaddon.process.server.fixture.ECHO_ID
import com.davils.kaddon.process.server.fixture.EXIT_CODE
import com.davils.kaddon.process.server.fixture.FakeLauncher
import com.davils.kaddon.process.server.fixture.MapSettings
import com.davils.kaddon.process.server.fixture.ProcessBench
import com.davils.kaddon.process.server.fixture.processBench
import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kaddon.testing.TestManifests
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration.Companion.seconds

private suspend fun ProcessBench.refusalOf(
    launcher: FakeLauncher,
    settings: Settings = Settings.Empty,
    configure: ProcessIsolationBuilder.() -> Unit = {},
): ProcessLoadFailure? = refusal(isolation = isolationOf(launcher, configure), bytes = archiveOf(), settings = settings)

private fun ProcessLoadFailure?.rejection(): CallFailure? {
    val started = this as? ProcessLoadFailure.NotStarted
    val rejected = started?.failure as? ProcessFailure.Rejected
    return rejected?.failure
}

class LoadFailureTest : FunSpec({
    coroutineTestScope = true

    context("an archive the host refuses") {
        test("is not read, not verified or not configured and starts no process") {
            processBench(testCoroutineScheduler) {
                val launcher = launcherOf(clients.serving)
                val isolation = isolationOf(launcher)
                refusal(isolation, ByteString(1)).shouldBeInstanceOf<ProcessLoadFailure.Unreadable>()
                val unsigned = archives.archive(TestManifests.manifest(ECHO_ID))
                refusal(isolation, unsigned) shouldBe ProcessLoadFailure.Unverified(VerificationFailure.Unsigned)
                val keys = (0..Limits.MAX_SETTINGS).map { index -> "key$index" }
                val tooMany = MapSettings(keys.associateWith { _ -> "value" })
                refusalOf(launcher, tooMany) shouldBe ProcessLoadFailure.InvalidSettings
                refusalOf(launcher, MapSettings(mapOf("key" to null))) shouldBe ProcessLoadFailure.InvalidSettings
                refusalOf(launcher, MapSettings(mapOf("key" to "\uD800"))) shouldBe ProcessLoadFailure.InvalidSettings
                launcher.processes.shouldBeEmpty()
            }
        }
    }

    context("a client that does not start") {
        test("is reported and its process ended") {
            processBench(testCoroutineScheduler) {
                refusalOf(launcherOf(clients.exiting)) shouldBe
                    ProcessLoadFailure.NotStarted(ProcessFailure.Exited(EXIT_CODE))
                val silent = launcherOf(clients.silent)
                refusalOf(silent) { timeouts { handshake = 1.seconds } } shouldBe
                    ProcessLoadFailure.NotStarted(ProcessFailure.NotConnected)
                silent.processes.single().isAlive shouldBe false
                refusalOf(launcherOf(clients.impostor)) shouldBe
                    ProcessLoadFailure.NotStarted(ProcessFailure.Refused(ProtocolFailure.Unauthorized))
                val refusing = launcherOf(clients.refusing)
                val rejection = refusalOf(refusing).rejection()
                rejection.shouldBeInstanceOf<CallFailure.Closed>().reason shouldBe ByeReason.Failed
                refusing.processes.single().isAlive shouldBe false
                val greeting = refusalOf(launcherOf(clients.greeting))
                greeting.rejection().shouldBeInstanceOf<CallFailure.Closed>()
                val unpacking = refusalOf(launcherOf(clients.unpacking))
                unpacking.rejection().shouldBeInstanceOf<CallFailure.Closed>()
                wire.isRefusing.set(true)
                refusalOf(launcherOf(clients.serving)) shouldBe
                    ProcessLoadFailure.NotStarted(ProcessFailure.Unreachable)
            }
        }

        test("is not connected when the address stops listening") {
            processBench(testCoroutineScheduler) {
                wire.hangUp()
                val launcher = launcherOf(clients.serving)
                refusalOf(launcher) shouldBe ProcessLoadFailure.NotStarted(ProcessFailure.NotConnected)
                launcher.processes.single().isAlive shouldBe false
            }
        }

        test("leaves nothing behind when the launcher fails") {
            processBench(testCoroutineScheduler) {
                val isolation = isolationOf(launcherOf(clients.serving)) { launcher = BrokenLauncher }
                val bytes = archiveOf()
                shouldThrow<IllegalStateException> { refusal(isolation, bytes) }
                wire.closes.get() shouldBe 1
            }
        }

        test("is refused while the same addon loads and when the host has the addon already") {
            processBench(testCoroutineScheduler) {
                val launcher = launcherOf(clients.silent, clients.serving)
                val isolation = isolationOf(launcher) { timeouts { handshake = 1.seconds } }
                val bytes = archiveOf()
                val first = async { refusal(isolation, bytes) }
                settle()
                refusal(isolation, bytes) shouldBe ProcessLoadFailure.Busy
                first.await() shouldBe ProcessLoadFailure.NotStarted(ProcessFailure.NotConnected)
                refusal(isolation, bytes) shouldBe null
                refusal(isolation, bytes).shouldBeInstanceOf<ProcessLoadFailure.NotLoaded>()
                launcher.processes.last().isAlive shouldBe false
            }
        }
    }
})
