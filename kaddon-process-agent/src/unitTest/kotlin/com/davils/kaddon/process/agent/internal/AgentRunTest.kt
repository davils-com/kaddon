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

package com.davils.kaddon.process.agent.internal

import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.process.agent.Agent
import com.davils.kaddon.process.agent.AgentConfiguration
import com.davils.kaddon.process.agent.AgentEnvironment
import com.davils.kaddon.process.agent.fixture.ADDRESS
import com.davils.kaddon.process.agent.fixture.AgentBench
import com.davils.kaddon.process.agent.fixture.ECHO
import com.davils.kaddon.process.agent.fixture.FixtureConfiguration
import com.davils.kaddon.process.agent.fixture.HOST_VERSION
import com.davils.kaddon.process.agent.fixture.RefusingConfiguration
import com.davils.kaddon.process.agent.fixture.SETTING
import com.davils.kaddon.process.agent.fixture.TICKS
import com.davils.kaddon.process.agent.fixture.TOKEN
import com.davils.kaddon.process.agent.fixture.agentRun
import com.davils.kaddon.process.agent.fixture.archiveOf
import com.davils.kaddon.process.agent.fixture.hostVariables
import com.davils.kaddon.process.agent.fixture.withAgent
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotBeEmpty
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.io.bytestring.ByteString
import java.util.concurrent.atomic.AtomicInteger

private const val ECHO_ID: String = "com.acme.echo"

private suspend fun AgentBench.opened() {
    session.accept(TOKEN, HOST_VERSION) shouldBe Outcome.Success(Unit)
}

private suspend fun AgentBench.loaded() {
    opened()
    session.load(archiveOf(ECHO_ID)) shouldBe Outcome.Success(Unit)
}

private suspend fun AgentBench.configured(settings: Map<String, String> = emptyMap()) {
    loaded()
    session.configure(settings) shouldBe Outcome.Success(Unit)
}

private fun countingConnector(calls: AtomicInteger): Connector = Connector { _ ->
    calls.incrementAndGet()
    null
}

class AgentRunTest : FunSpec({
    context("an agent that runs an addon") {
        test("serves its channels, publishes its notifications, answers health checks and stops when asked") {
            withAgent {
                coroutineScope {
                    val logger = async { firstLogger() }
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

        test("ends when the host closes after the start without asking to stop") {
            withAgent(FixtureConfiguration(level = LogLevel.Error)) {
                configured()
                session.start() shouldBe Outcome.Success(Unit)
                session.call(ECHO, "world") shouldBe Outcome.Success(" world")
                session.close()
                ended()
            }
        }
    }

    context("an agent that does not run an addon") {
        test("closes the session as failed when its verifier refuses the archive and says why") {
            withAgent(RefusingConfiguration()) {
                coroutineScope {
                    val messages = async { messages() }
                    configured()
                    session.start().shouldBeInstanceOf<Outcome.Failure<CallFailure>>()
                    messages.await() shouldContain "The agent did not start its addon"
                    closedReason() shouldBe ByeReason.Failed
                    ended()
                }
            }
        }

        test("ends when the host refuses its token") {
            withAgent {
                val refused = session.accept(ByteString(ByteArray(size = 32)), HOST_VERSION)
                refused.shouldBeInstanceOf<Outcome.Failure<*>>()
                ended()
            }
        }

        test("ends when the host closes before it sends the archive, the settings or the start") {
            withAgent {
                opened()
                session.close()
                ended()
            }
            withAgent {
                loaded()
                session.close()
                ended()
            }
            withAgent {
                configured()
                session.close()
                ended()
            }
        }
    }

    context("the environment of an agent") {
        test("is left alone without a valid token and address") {
            val calls = AtomicInteger()
            val token = AgentEnvironment.tokenText(TOKEN)
            val environments = listOf(
                emptyMap(),
                mapOf(AgentEnvironment.TOKEN to token),
                mapOf(AgentEnvironment.ADDRESS to ADDRESS),
                mapOf(AgentEnvironment.TOKEN to "00", AgentEnvironment.ADDRESS to ADDRESS),
                mapOf(AgentEnvironment.TOKEN to token, AgentEnvironment.ADDRESS to "nowhere"),
            )
            environments.forEach { variables ->
                val run = agentRun(variables = variables, connector = countingConnector(calls))
                run.run()
                run.toString() shouldBe "AgentRun(AgentConfiguration.Default)"
            }
            calls.get() shouldBe 0
        }

        test("ends when the address cannot be reached") {
            val calls = AtomicInteger()
            agentRun(variables = hostVariables(), connector = countingConnector(calls)).run()
            calls.get() shouldBe 1
        }

        test("runs nothing when the process was not started by a host or finds several configurations") {
            runAgent(variables = { _ -> null })
            runAgent(found = { listOf(AgentConfiguration.Default, AgentConfiguration.Default) })
            Agent.main()
        }
    }
})
