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
import com.davils.konnect.ipc.core.address.IpcAddress

/**
 * Returns the address at which the server waits for the client of an addon: the application implements it, usually with
 * an [IpcAddress.Named] of the user scope and a fresh name, which Konnect binds in a directory only the current user
 * reaches.
 *
 * It is asked once for every start of a client, restarts included. The server binds the address before it starts the
 * client, accepts exactly one connection and closes it at once, so an address is free again once the client connected
 * or the start failed. Two clients that run at the same time need two addresses; an address that is in use fails the
 * start with [ProcessFailure.Unreachable].
 *
 * @since 1.0.0
 */
public fun interface ClientAddresses {
    /**
     * Returns the address for a start of the client of [addon].
     *
     * @param addon the addon the client will run.
     * @return the address.
     * @since 1.0.0
     */
    public fun addressFor(addon: AddonId): IpcAddress
}
