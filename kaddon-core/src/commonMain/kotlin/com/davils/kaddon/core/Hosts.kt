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

import com.davils.knot.shutdown.ShutdownReason
import com.davils.knot.shutdown.report.ShutdownReport
import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.identity.generator.UuidGenerator
import com.davils.kore.core.identity.generator.UuidV7Generator
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.outcome.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

private const val RUN_SOURCE: String = "kaddon.host.run"

/**
 * Describes a host of addons, in the manner of an application of Ktor: an identity and the addons it starts with, each
 * with a validated configuration.
 *
 * ```
 * val host = kaddon(scope) {
 *     identity {
 *         name = "atlas"
 *         version = SemanticVersion.parse("1.0.0")
 *     }
 *     install(Ledger)
 *     install(Billing) { currency = "EUR" }
 * }
 * host.run()
 * ```
 *
 * Every problem of the description, a missing identity, an invalid configuration, an addon that is installed twice,
 * a missing dependency, a cycle or an addon whose setup fails, is reported at once, and nothing starts. The setups of
 * the addons run here, contained. The returned host is [HostState.Created]; [Host.start] or [run] starts it. Nothing
 * global is created: every coroutine of the host runs in [scope] and on [dispatcher].
 *
 * @param scope the scope the host runs in; every coroutine of the host is cancelled with [scope].
 * @param dispatcher the dispatcher the addons start and work on; [Dispatchers.Default] by default.
 * @param instances the source of the identifier of this instance of the host.
 * @param configure describes the host.
 * @return the host, not started yet.
 * @throws com.davils.kore.core.validation.report.ValidationException if the description is invalid.
 * @throws IllegalStateException if the shutdown the description names refuses the tasks of the host, such as when it
 *   already serves a host of the same name.
 * @since 1.0.0
 */
public fun kaddon(
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    instances: UuidGenerator<UuidV7> = UuidV7Generator,
    configure: HostBuilder.() -> Unit,
): Host {
    val builder = HostBuilder(instances.next())
    builder.configure()
    return Host(configuration = builder.build(), scope = scope, dispatcher = dispatcher)
}

/**
 * Starts the host and waits until its shutdown ended, in the manner of `start(wait = true)` of Ktor.
 *
 * When the start fails, every addon that already started is stopped, the shutdown of the host runs to release what
 * the host holds, and the failure is returned. When an addon concludes the start, as [HostOutcome.Concluded]
 * describes, the shutdown of the host runs at once and its report is returned; a caller that must tell a concluded
 * start apart calls [Host.start] instead. Otherwise the call returns once a caller, an addon or a fatal failure shut
 * the host down.
 *
 * @receiver the host, not started yet.
 * @return the report of the shutdown, or why the host did not start.
 * @since 1.0.0
 */
public suspend fun Host.run(): Outcome<ShutdownReport, StartFailure> {
    val outcome = start()
    val isRunning = outcome.getOrNull() == HostOutcome.Running
    if (isRunning) return Outcome.Success(shutdown.awaitTermination())
    val report = stop(ShutdownReason.Requested(source = RUN_SOURCE))
    return outcome.map { _ -> report }
}
