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

import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.process.server.fixture.ECHO
import com.davils.kaddon.process.server.fixture.Oversize
import com.davils.kaddon.process.server.fixture.SLOW
import com.davils.kaddon.process.server.fixture.TICKS
import com.davils.kaddon.process.server.fixture.WrongDigest
import com.davils.kaddon.process.server.fixture.WrongToken
import com.davils.kaddon.process.server.fixture.awaitEnded
import com.davils.kaddon.process.server.fixture.clients
import com.davils.kaddon.process.server.fixture.tampering
import com.davils.kaddon.process.server.fixture.withIsolation
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first

class ProcessIsolationIntegrationTest : FunSpec({
    test("serves a call and a notification of a signed addon in a child JVM and ends the child with the host") {
        withIsolation {
            val remote = loaded()
            remote.call(ECHO, "hello") shouldBe Outcome.Success("echo hello")
            remote.notifications(TICKS).first() shouldBe "tick"
            val children = clients()
            children.size shouldBe 1
            val _ = host.stop()
            children.single().isAlive shouldBe false
        }
    }

    test("starts a new child with a new token when the child is killed") {
        withIsolation {
            val remote = loaded()
            val first = clients().single()
            first.destroyForcibly() shouldBe true
            awaitEvent { event -> event is ProcessEvent.Started && event.restarts == 1 }
            remote.call(ECHO, "again") shouldBe Outcome.Success("echo again")
            val second = clients().single()
            second.pid() shouldNotBe first.pid()
            losses().size shouldBe 1
            val handle = host.handles.value.single()
            handle.state.first { state -> state == AddonState.Running }
            host.health().status shouldBe HealthStatus.Up
        }
    }

    test("answers a call the addon does not answer in time with a timeout") {
        withIsolation {
            val remote = loaded()
            remote.call(SLOW, "late") shouldBe Outcome.Failure(CallFailure.TimedOut)
            remote.call(ECHO, "still") shouldBe Outcome.Success("echo still")
        }
    }

    test("refuses a child that proves a wrong token and ends it") {
        withIsolation(configure = { listening = tampering(WrongToken) }) {
            load().failureOrNull() shouldBe
                ProcessLoadFailure.NotStarted(ProcessFailure.Refused(ProtocolFailure.Unauthorized))
            awaitEnded(clients())
            clients().shouldBeEmpty()
        }
    }

    test("closes the session of a child that announces an oversize frame and ends the child") {
        val oversize = Oversize()
        withIsolation(
            configure = {
                listening = tampering(oversize)
                restart = RestartPolicy.NEVER
            },
        ) {
            val remote = loaded()
            val child = clients().single()
            oversize.isArmed.set(true)
            awaitEvent { event -> event is ProcessEvent.GaveUp }
            remote.state.value shouldBe RemoteState.Failed
            awaitEnded(listOf(child))
        }
    }

    test("lets the client refuse an archive whose digest was changed on the way and ends it") {
        withIsolation(configure = { listening = tampering(WrongDigest) }) {
            val refusal = load().failureOrNull()
            refusal.shouldBeInstanceOf<ProcessLoadFailure.NotStarted>()
            awaitEnded(clients())
            clients().shouldBeEmpty()
        }
    }
})
