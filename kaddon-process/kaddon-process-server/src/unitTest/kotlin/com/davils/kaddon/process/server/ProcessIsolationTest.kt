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

import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.core.addon.AddonEvent
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.process.client.ClientEnvironment
import com.davils.kaddon.process.server.fixture.CLIENT_ADDRESS
import com.davils.kaddon.process.server.fixture.ECHO
import com.davils.kaddon.process.server.fixture.ECHO_ID
import com.davils.kaddon.process.server.fixture.TICKS
import com.davils.kaddon.process.server.fixture.processBench
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlin.time.Duration.Companion.seconds

private val ECHO_ADDON: AddonId = AddonId(ECHO_ID)

private const val TOKEN_HEX_LENGTH: Int = 64

class ProcessIsolationTest : FunSpec({
    coroutineTestScope = true

    test("loads an archive into a client that serves its channels and notifications through a proxy addon") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving)
            val isolation = isolationOf(launcher)
            val loaded = isolation.load(ArchiveSource.of(archiveOf()))
            val remote = checkNotNull(loaded.getOrNull()) { "Not loaded: $loaded" }
            remote.id shouldBe ECHO_ADDON
            remote.state.value shouldBe RemoteState.Running
            remote.call(ECHO, "hello") shouldBe Outcome.Success("echo hello")
            remote.notifications(TICKS).first() shouldBe "tick"
            remote.toString() shouldBe "RemoteAddon(com.acme.echo, Running)"
            val process = launcher.processes.single()
            process.variable(ClientEnvironment.ADDRESS) shouldBe "user:kaddon-test"
            process.variable(ClientEnvironment.TOKEN)?.length shouldBe TOKEN_HEX_LENGTH
            process.command.arguments shouldBe listOf("--serve")
            wire.addresses shouldBe listOf(CLIENT_ADDRESS)
            originOfAddon() shouldBe "process"
            testCoroutineScheduler.advanceTimeBy(6.seconds)
            host.health().status shouldBe HealthStatus.Up
            events.payloads shouldBe listOf(ProcessEvent.Started(addon = ECHO_ADDON, restarts = 0))
            messages() shouldContainAll listOf(
                "The process of an addon started",
                "The process of an addon logged a record",
            )
        }
    }

    test("stops the client, waits for its process and ends the notifications when the addon is unloaded") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving)
            val remote = loaded(isolationOf(launcher))
            val ticks = async { remote.notifications(TICKS).toList() }
            testCoroutineScheduler.advanceTimeBy(1.seconds)
            host.unload(ECHO_ADDON).shouldBeInstanceOf<Outcome.Success<*>>()
            remote.state.value shouldBe RemoteState.Stopped
            ticks.await().isNotEmpty() shouldBe true
            remote.call(ECHO, "hello") shouldBe Outcome.Failure(CallFailure.NotOpen)
            val process = launcher.processes.single()
            process.isAlive shouldBe false
            settle()
            messages() shouldContain
                "The process of an addon wrote to its standard streams"
        }
    }

    test("reports the health the client answers and ends every process when the host stops") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.degraded)
            val isolation = isolationOf(launcher) {
                timeouts {
                    heartbeat = 1.seconds
                }
            }
            val _ = isolation.load(ArchiveSource.of(archiveOf()))
            testCoroutineScheduler.advanceTimeBy(2.seconds)
            host.health().status shouldBe HealthStatus.Degraded
            val _ = host.stop()
            launcher.processes.single().isAlive shouldBe false
            addonEvents.payloads.filterIsInstance<AddonEvent.Failed>() shouldBe emptyList()
        }
    }

    test("hands every process a token of its own") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving)
            val isolation = isolationOf(launcher)
            val _ = isolation.load(ArchiveSource.of(archiveOf()))
            val _ = isolation.load(ArchiveSource.of(archiveOf("com.acme.other")))
            val tokens = launcher.processes.map { process -> process.variable(ClientEnvironment.TOKEN) }
            tokens.size shouldBe 2
            tokens[0] shouldNotBe tokens[1]
        }
    }
})
