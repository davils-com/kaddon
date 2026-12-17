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

package com.davils.kaddon.remote.channel

/**
 * A channel the server calls and the addon process serves: a name and the codecs of its requests and responses.
 *
 * Both sides declare the same channel, usually as a top-level value of an API both depend on:
 * ```
 * val Invoices = RemoteChannel(ChannelName("billing.invoices"), RemoteCodecs.text(), RemoteCodecs.bytes)
 * ```
 *
 * @param Req the type of the requests.
 * @param Res the type of the responses.
 * @property name the name of the channel.
 * @property request the codec of the requests.
 * @property response the codec of the responses.
 * @constructor Creates the channel.
 * @since 1.0.0
 */
public class RemoteChannel<Req, Res>(
    public val name: ChannelName,
    public val request: RemoteCodec<Req>,
    public val response: RemoteCodec<Res>,
) {
    /**
     * Compares the name and both codecs.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same channel.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is RemoteChannel<*, *> && other.name == name && other.request == request && other.response == response

    /**
     * Hashes the name and both codecs.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(name, request, response).hashCode()

    /**
     * Shows the name.
     *
     * @return the channel as text.
     * @since 1.0.0
     */
    override fun toString(): String = "RemoteChannel($name)"
}
