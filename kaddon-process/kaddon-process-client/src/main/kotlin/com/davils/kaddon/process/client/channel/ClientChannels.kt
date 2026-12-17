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

import com.davils.kaddon.core.extension.ExtensionPoint
import com.davils.kaddon.core.extension.extensionPoint

/**
 * The extension points through which an addon in a client offers channels to the server outside its process.
 *
 * The client declares both points in the host it creates for the addon. The addon extends them in its setup, as it
 * extends any point of `kaddon-core`:
 *
 * ```kotlin
 * val Invoices = RemoteChannel(ChannelName("billing.invoices"), RemoteCodecs.text(), RemoteCodecs.text())
 *
 * val Billing = createAddon<Billing>("billing") {
 *     extend(ClientChannels.SERVED, ServedChannel(Invoices) { request -> invoiceFor(request) })
 *     extend(ClientChannels.PUBLISHED, PublishedChannel(Paid, payments))
 *     start { Billing() }
 * }
 * ```
 *
 * The client reads the extensions once the addon started and serves them until the session ends; an extension added
 * later is not served. Each point takes one extension per channel name: a second extension of the same name is refused
 * and fails the load of the addon. The class space of the addon shares the packages of this point and of
 * `com.davils.kaddon.remote.channel` with the client.
 *
 * @since 1.0.0
 */
public object ClientChannels {
    /**
     * The channels the server calls, keyed by their name.
     *
     * @since 1.0.0
     */
    public val SERVED: ExtensionPoint<ServedChannel<*, *>> =
        extensionPoint(name = "kaddon.process.client.served") { key { served -> served.channel.name.value } }

    /**
     * The notifications the server receives, keyed by the name of their channel.
     *
     * @since 1.0.0
     */
    public val PUBLISHED: ExtensionPoint<PublishedChannel<*>> =
        extensionPoint(name = "kaddon.process.client.published") { key { published -> published.channel.name.value } }
}
