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

package com.davils.kaddon.remote.session

import com.davils.kaddon.core.Host

/**
 * Creates the side of the server of a session over [connection] with the options [block] describes, validated at once,
 * and starts to read the connection in the scope of [host].
 * ```
 * val session = serverSession(host, connection) {
 *     timeouts { call = 5.seconds }
 * }
 * session.accept(token, version).getOrThrow()
 * session.load(archive)
 * ```
 *
 * @param host the host whose scope, dispatcher, time source, event bus and meter registry the session uses.
 * @param connection the connection to the addon process, which the session owns from now on.
 * @param block describes the options.
 * @return the session, waiting for the `Hello` of the addon process.
 * @throws com.davils.kore.core.validation.report.ValidationException if a limit or a timeout lies outside its bounds,
 *   with every problem reported at once.
 * @since 1.0.0
 */
public fun serverSession(
    host: Host,
    connection: Connection,
    block: SessionOptionsBuilder.() -> Unit = {},
): ServerSession = ServerSession(host = host, connection = connection, options = optionsOf(block))

/**
 * Creates the side of the client of a session over [connection] with the options [block] describes, validated at
 * once, and starts to read the connection in the scope of [host].
 * ```
 * val session = clientSession(host, connection)
 * session.hello(token)
 * val archive = session.archive()
 * ```
 *
 * @param host the host of the addon process whose scope, dispatcher, time source, event bus and meter registry the
 *   session uses.
 * @param connection the connection to the server, which the session owns from now on.
 * @param block describes the options.
 * @return the session, ready to send its `Hello`.
 * @throws com.davils.kore.core.validation.report.ValidationException if a limit or a timeout lies outside its bounds,
 *   with every problem reported at once.
 * @since 1.0.0
 */
public fun clientSession(
    host: Host,
    connection: Connection,
    block: SessionOptionsBuilder.() -> Unit = {},
): ClientSession = ClientSession(host = host, connection = connection, options = optionsOf(block))

private fun optionsOf(block: SessionOptionsBuilder.() -> Unit): SessionOptions {
    val builder = SessionOptionsBuilder()
    builder.block()
    return builder.build()
}
