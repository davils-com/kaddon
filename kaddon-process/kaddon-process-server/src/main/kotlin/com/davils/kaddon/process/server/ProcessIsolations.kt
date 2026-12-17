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

import com.davils.kaddon.core.Host
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Creates the process isolation of [host]: it loads addon archives into processes of their own and stands in [host]
 * for each with a proxy addon.
 *
 * ```kotlin
 * val isolation = processIsolation(host) {
 *     launcher = processLauncher(host.scope, Dispatchers.IO)
 *     command = ClientCommand { _ ->
 *         command(javaExecutable) {
 *             arguments("-Xmx256m", "-cp", clientClassPath, "com.davils.kaddon.process.client.Client")
 *             timeout = 24.hours
 *         }
 *     }
 *     addresses = ClientAddresses { addon -> IpcAddress.Named(IpcName("addon-${addon.value}")) }
 *     verifier = SignedArchiveVerifier(anchors = trustAnchors, revocation = revocation)
 * }
 * val billing = isolation.load(ArchiveSource.of(archive)).getOrNull()
 * ```
 *
 * @param host the host.
 * @param dispatcher the dispatcher of the blocking calls of the connections to the clients, one made for blocking work.
 * @param block declares the isolation.
 * @return the process isolation.
 * @throws com.davils.kore.core.validation.report.ValidationException if the declaration breaks a rule; the report lists
 *   every problem with the codes of [ViolationCodes].
 * @since 1.0.0
 */
public fun processIsolation(
    host: Host,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    block: ProcessIsolationBuilder.() -> Unit,
): ProcessIsolation {
    val builder = ProcessIsolationBuilder(host = host, dispatcher = dispatcher)
    builder.block()
    return builder.build()
}
