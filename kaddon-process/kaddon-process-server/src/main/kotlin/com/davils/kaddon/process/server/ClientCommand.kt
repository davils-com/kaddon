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

import com.davils.kaddon.core.addon.AddonId
import com.davils.knot.process.Command

/**
 * Returns the command that starts the client of an addon: the application implements it, usually as `java` with the
 * options of the JVM, the class path or module path of the client and the main class
 * `com.davils.kaddon.process.client.Client`.
 *
 * It is asked once for every start of a client, restarts included. Kaddon then starts a copy of the returned command
 * whose environment holds the variables of the command and, on top of them,
 * [com.davils.kaddon.process.client.ClientEnvironment.TOKEN] and
 * [com.davils.kaddon.process.client.ClientEnvironment.ADDRESS]; the token never appears in the arguments. Everything
 * else the client receives, such as its working directory, its other variables, its timeout and the limits of the JVM,
 * is the choice of the application. The timeout of the command ends the client when it runs out, which counts as a lost
 * process, so it should be long, at most 24 hours as Knot allows, and longer than the stable period of
 * [RestartPolicy.backoff], which then restarts the client at once after every such end without giving it up.
 *
 * Process isolation runs the client as the user of the host, without a sandbox of the operating system. Containment
 * beyond the JVM, such as another user, seccomp, a container or limits of memory and processes, is added by the
 * application in the command it returns.
 *
 * @since 1.0.0
 */
public fun interface ClientCommand {
    /**
     * Returns the command for a start of the client of [addon].
     *
     * @param addon the addon the client will run.
     * @return the command, without the token.
     * @since 1.0.0
     */
    public fun commandFor(addon: AddonId): Command
}
