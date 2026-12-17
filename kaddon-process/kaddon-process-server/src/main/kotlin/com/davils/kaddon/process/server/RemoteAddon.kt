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
import com.davils.kaddon.remote.channel.NotificationChannel
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kore.core.outcome.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The instance of the proxy addon that stands in a host for an addon in a process of its own. Other addons find it
 * through the lookup of the host by the id of the addon and this class, and reach the addon through its channels.
 *
 * The instance stays the same across restarts; every call goes to the process that runs at that moment. Everything a
 * call returns comes from a process that may be hostile: the codecs of the channels decode it within the limits of
 * `kaddon-remote`, and the caller treats it as untrusted input.
 *
 * Thread-safe.
 *
 * @since 1.0.0
 */
public interface RemoteAddon {
    /**
     * The id of the addon.
     *
     * @since 1.0.0
     */
    public val id: AddonId

    /**
     * The state of the process of the addon.
     *
     * @since 1.0.0
     */
    public val state: StateFlow<RemoteState>

    /**
     * Calls [channel] of the addon with [request], within the call timeout.
     *
     * @param Req the request.
     * @param Res the response.
     * @param channel the channel.
     * @param request the request.
     * @return the response, or [CallFailure.NotOpen] while no process runs, or the failure of the call.
     * @since 1.0.0
     */
    public suspend fun <Req, Res> call(channel: RemoteChannel<Req, Res>, request: Req): Outcome<Res, CallFailure>

    /**
     * Returns the notifications of the addon on [channel], decoded with the codec of the channel; a value that does
     * not decode is dropped and counted.
     *
     * A collection takes part from the moment it starts to collect, before its first suspension, and receives every
     * notification of [channel] that the session of the current process takes from then on. It takes part in the
     * session of every process that starts while it collects, restarts included, as soon as the server accepts the
     * connection of that process and before the process can send anything, so it misses none of its notifications.
     * It receives the notifications of each process in the order that process sent them, and every notification of a
     * process before any of the next one. While the addon is [RemoteState.Restarting] the collection stays open and
     * waits for the next process; no process runs then, so nothing is sent, and a notification that a lost process
     * sent after its session closed is lost with it.
     *
     * For each process, a collection buffers at most `SessionOptionsBuilder.DEFAULT_NOTIFICATION_BUFFER`
     * notifications that it has not yet received, besides the one it is handed. When one more arrives for a collection
     * whose buffer is full, that collection loses this newest notification, which is counted, and the session stays
     * open, as `ViolationPolicy.Drop` of `kaddon-remote` says; other collections still receive it. A collection that
     * falls behind across restarts holds such a buffer for every process it has not yet drained.
     *
     * Once the addon is [RemoteState.Stopped] or [RemoteState.Failed], which is final, or the scope of its host ends,
     * no process follows: a collection first receives every notification that the last process sent before its
     * session closed and that it still buffers, then ends. A collection that starts after that ends at once.
     *
     * @param T the values.
     * @param channel the channel.
     * @return the values.
     * @since 1.0.0
     */
    public fun <T> notifications(channel: NotificationChannel<T>): Flow<T>
}
