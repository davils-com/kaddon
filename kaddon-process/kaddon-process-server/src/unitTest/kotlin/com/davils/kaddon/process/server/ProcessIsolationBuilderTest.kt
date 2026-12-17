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

import com.davils.kaddon.archive.archiveReader
import com.davils.kaddon.process.server.fixture.processBench
import com.davils.konnect.ipc.core.access.IpcAccess
import com.davils.kore.core.validation.report.ValidationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.testCoroutineScheduler
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldStartWith
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

class ProcessIsolationBuilderTest : FunSpec({
    coroutineTestScope = true

    test("needs a launcher, a command, addresses and a verifier") {
        processBench(testCoroutineScheduler) {
            val refusal = shouldThrow<ValidationException> { processIsolation(host) {} }
            refusal.report.errors.map { violation -> violation.code } shouldBe listOf(
                ViolationCodes.MISSING_LAUNCHER,
                ViolationCodes.MISSING_COMMAND,
                ViolationCodes.MISSING_ADDRESSES,
                ViolationCodes.MISSING_VERIFIER,
            )
        }
    }

    test("refuses timeouts that are not positive or longer than their limit") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving)
            val refusal = shouldThrow<ValidationException> {
                isolationOf(launcher) {
                    timeouts {
                        handshake = Duration.ZERO
                        start = 1.hours
                        call = -1.seconds
                        stop = Duration.ZERO
                        heartbeat = Duration.INFINITE
                        health = Duration.ZERO
                    }
                }
            }
            refusal.report.errors.map { violation -> violation.code } shouldBe
                List(size = 6) { _ -> ViolationCodes.INVALID_TIMEOUT }
        }
    }

    test("keeps what it was given and defaults the rest") {
        processBench(testCoroutineScheduler) {
            val launcher = launcherOf(clients.serving)
            val isolation = isolationOf(launcher)
            isolation.host shouldBe host
            isolation.launcher shouldBe launcher
            isolation.access shouldBe IpcAccess.CURRENT_USER
            isolation.timeouts shouldBe Timeouts.DEFAULT
            isolation.restart.toString() shouldBe "BackoffRestarts(5)"
            isolation.command shouldNotBe null
            isolation.addresses shouldNotBe null
            isolation.reader shouldNotBe null
            isolation.toString() shouldStartWith "ProcessIsolation(host=test-host, verifier="
            val built = AtomicReference<ProcessIsolationBuilder>()
            val custom = isolationOf(launcher) {
                built.set(this)
                restart = RestartPolicy.NEVER
                reader = archiveReader()
                access = IpcAccess.CURRENT_USER
                timeouts { call = 2.seconds }
                val values = listOf(this.launcher, command, addresses, verifier, reader, restart)
                values.all { value -> value != null } shouldBe true
            }
            shouldThrow<IllegalStateException> { built.get().restart = null }
            custom.restart shouldBe RestartPolicy.NEVER
            custom.reader shouldNotBe isolation.reader
            custom.timeouts.call shouldBe 2.seconds
            custom.timeouts shouldNotBe Timeouts.DEFAULT
        }
    }
})
