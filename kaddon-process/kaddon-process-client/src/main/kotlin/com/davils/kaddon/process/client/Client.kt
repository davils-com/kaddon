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

package com.davils.kaddon.process.client

import com.davils.kaddon.process.client.internal.runClient

/**
 * The program of an addon process: the main class a server of `kaddon-process-server` starts in a JVM of its own.
 *
 * The client reads [ClientEnvironment.TOKEN] and [ClientEnvironment.ADDRESS] from its environment, connects to the
 * address over Konnect, trusting only a server of the current user, and opens the session of `kaddon-remote` with the
 * token. It receives the archive, which the protocol checks against the SHA-256 the server sent, and its settings,
 * and when the server asks it to start, it creates a host of its own with the version the server announced, loads
 * the archive into it with an `ArchiveLoader` that verifies it with [ClientConfiguration.verifier], serves the
 * channels and publishes the notifications that addon offers through
 * [com.davils.kaddon.process.client.channel.ClientChannels] and answers the health probes of the server with the
 * health of its own host. When the server asks it to stop, it stops its host and reports that it stopped.
 *
 * The client ends by returning from [main] once the session closed, whatever closed it: the server, a violation of
 * the protocol or the loss of the connection. It never ends the JVM itself. An addon that keeps threads of its own
 * alive can keep the JVM running; the server then ends the process tree after its stop timeout.
 *
 * @since 1.0.0
 */
public object Client {
    /**
     * Runs the client until its session closed. Returns at once if the environment does not hold a token and an
     * address, if the address cannot be reached or if more than one [ClientConfiguration] is on the class path.
     *
     * @since 1.0.0
     */
    @JvmStatic
    public fun main() {
        runClient()
    }
}
