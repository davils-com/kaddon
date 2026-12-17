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

package com.davils.kaddon.process.client.channel

import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.session.ClientSession

/**
 * A channel an addon in a client serves: the server calls [channel] and the client answers with [handler]. An extension
 * of [ClientChannels.SERVED].
 *
 * The handler runs in the scope of the session of the client; a failure is answered as a fault of the call and never
 * shown to the server, and a call that outlasts the call timeout of the server is answered as timed out there.
 *
 * Immutable and thread-safe if [handler] is.
 *
 * @param Req the request.
 * @param Res the response.
 * @property channel the channel.
 * @property handler answers a request.
 * @since 1.0.0
 */
public class ServedChannel<Req, Res>(
    public val channel: RemoteChannel<Req, Res>,
    public val handler: suspend (Req) -> Res,
) {
    internal fun serveOn(session: ClientSession) {
        session.serve(channel = channel, handler = handler)
    }

    /**
     * Shows the name of the channel.
     *
     * @return the served channel as text.
     * @since 1.0.0
     */
    override fun toString(): String = "ServedChannel(${channel.name})"
}
