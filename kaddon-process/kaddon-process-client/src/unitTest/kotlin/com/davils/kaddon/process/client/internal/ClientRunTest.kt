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

import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.process.client.Client
import com.davils.kaddon.process.client.ClientConfiguration
import com.davils.kaddon.process.client.ClientEnvironment
import com.davils.kaddon.process.client.fixture.ADDRESS
import com.davils.kaddon.process.client.fixture.ClientBench
import com.davils.kaddon.process.client.fixture.ECHO
import com.davils.kaddon.process.client.fixture.FixtureConfiguration
import com.davils.kaddon.process.client.fixture.RefusingConfiguration
import com.davils.kaddon.process.client.fixture.SERVER_VERSION
import com.davils.kaddon.process.client.fixture.SETTING
import com.davils.kaddon.process.client.fixture.TICKS
import com.davils.kaddon.process.client.fixture.TOKEN
import com.davils.kaddon.process.client.fixture.archiveOf
import com.davils.kaddon.process.client.fixture.clientRun
import com.davils.kaddon.process.client.fixture.serverVariables
import com.davils.kaddon.process.client.fixture.withClient
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotBeEmpty
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.io.bytestring.ByteString
import java.util.concurrent.atomic.AtomicInteger

private const val ECHO_ID: String = "com.acme.echo"

private suspend fun ClientBench.opened() {
    session.accept(TOKEN, SERVER_VERSION) shouldBe Outcome.Success(Unit)
}

private suspend fun ClientBench.loaded() {
    opened()
    session.load(archiveOf(ECHO_ID)) shouldBe Outcome.Success(Unit)
}

private suspend fun ClientBench.configured(settings: Map<String, String> = emptyMap()) {
    loaded()
    session.configure(settings) shouldBe Outcome.Success(Unit)
}

private fun countingConnector(calls: AtomicInteger): Connector = Connector { _ ->
    calls.incrementAndGet()
    null
}

class ClientRunTest : FunSpec({
    context("a client that runs an addon") {
        test("serves its channels, publishes its notifications, answers health checks and stops when asked") {
            withClient {
                coroutineScope {
                    val logger = async(start = CoroutineStart.UNDISPATCHED) { firstLogger() }
                    configured(mapOf(SETTING to "hello"))
                    session.start() shouldBe Outcome.Success(Unit)
                    session.call(ECHO, "world") shouldBe Outcome.Success("hello world")
                    session.notifications(TICKS).first() shouldBe "tick"
                    session.health() shouldBe Outcome.Success(HealthStatus.Degraded)
                    logger.await().shouldNotBeEmpty()
                    session.stop() shouldBe Outcome.Success(Unit)
                    session.close()
                    ended()
                }
            }
        }

        test("ends when the server closes after the start without asking to stop") {
            withClient(FixtureConfiguration(level = LogLevel.Error)) {
                configured()
                session.start() shouldBe Outcome.Success(Unit)
                session.call(ECHO, "world") shouldBe Outcome.Success(" world")
                session.close()
                ended()
            }
        }
    }

    context("a client that does not run an addon") {
        test("closes the session as failed when its verifier refuses the archive and says why") {
            withClient(RefusingConfiguration()) {
                coroutineScope {
                    val messages = async(start = CoroutineStart.UNDISPATCHED) { messages() }
                    configured()
                    session.start().shouldBeInstanceOf<Outcome.Failure<CallFailure>>()
                    messages.await() shouldContain "The client did not start its addon"
                    closedReason() shouldBe ByeReason.Failed
                    ended()
                }
            }
        }

        test("ends when the server refuses its token") {
            withClient {
                val refused = session.accept(ByteString(ByteArray(size = 32)), SERVER_VERSION)
                refused.shouldBeInstanceOf<Outcome.Failure<*>>()
                ended()
            }
        }

        test("ends when the server closes before it sends the archive, the settings or the start") {
            withClient {
                opened()
                session.close()
                ended()
            }
            withClient {
                loaded()
                session.close()
                ended()
            }
            withClient {
                configured()
                session.close()
                ended()
            }
        }
    }

    context("the environment of a client") {
        test("is left alone without a valid token and address") {
            val calls = AtomicInteger()
            val token = ClientEnvironment.tokenText(TOKEN)
            val environments = listOf(
                emptyMap(),
                mapOf(ClientEnvironment.TOKEN to token),
                mapOf(ClientEnvironment.ADDRESS to ADDRESS),
                mapOf(ClientEnvironment.TOKEN to "00", ClientEnvironment.ADDRESS to ADDRESS),
                mapOf(ClientEnvironment.TOKEN to token, ClientEnvironment.ADDRESS to "nowhere"),
            )
            environments.forEach { variables ->
                val run = clientRun(variables = variables, connector = countingConnector(calls))
                run.run()
                run.toString() shouldBe "ClientRun(ClientConfiguration.Default)"
            }
            calls.get() shouldBe 0
        }

        test("ends when the address cannot be reached") {
            val calls = AtomicInteger()
            clientRun(variables = serverVariables(), connector = countingConnector(calls)).run()
            calls.get() shouldBe 1
        }

        test("runs nothing when the process was not started by a server or finds several configurations") {
            runClient(variables = { _ -> null })
            runClient(found = { listOf(ClientConfiguration.Default, ClientConfiguration.Default) })
            Client.main()
        }
    }
})
