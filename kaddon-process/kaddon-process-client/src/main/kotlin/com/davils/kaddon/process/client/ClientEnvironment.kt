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

import com.davils.katalog.files.FilePath
import com.davils.konnect.ipc.core.address.IpcAddress
import com.davils.konnect.ipc.core.address.IpcName
import com.davils.konnect.ipc.core.address.IpcScope
import com.davils.kore.core.outcome.getOrNull
import com.davils.krypt.core.encoding.Hex
import kotlinx.io.bytestring.ByteString

/**
 * The environment variables through which a server hands its client what the client needs to connect back: the one-time
 * token of the session and the address of the connection.
 *
 * A server of `kaddon-process-server` sets both in the environment of the client process, never in its arguments, which
 * other users of the machine may read from the process table. The environment of a process is still readable by the
 * same user and by the administrator, so the token protects the connection against other users and against a process
 * that connects by accident, not against code that runs as the same user. A token is good for one start of one client.
 *
 * The token is the hexadecimal text of [Limits.TOKEN_BYTES] random bytes. The address is written by [addressText]:
 * `user:<name>` or `system:<name>` for an [IpcAddress.Named], `pipe:<name>` for an [IpcAddress.WindowsPipe] and
 * `unix:<path>` for an [IpcAddress.UnixSocket].
 *
 * Thread-safe.
 *
 * @since 1.0.0
 */
public object ClientEnvironment {
    /**
     * The name of the variable that holds the token.
     *
     * @since 1.0.0
     */
    public const val TOKEN: String = "KADDON_CLIENT_TOKEN"

    /**
     * The name of the variable that holds the address.
     *
     * @since 1.0.0
     */
    public const val ADDRESS: String = "KADDON_CLIENT_ADDRESS"

    private const val USER: String = "user:"
    private const val SYSTEM: String = "system:"
    private const val PIPE: String = "pipe:"
    private const val UNIX: String = "unix:"

    /**
     * Writes [token] as the value of [TOKEN].
     *
     * @param token the token.
     * @return its hexadecimal text.
     * @since 1.0.0
     */
    public fun tokenText(token: ByteString): String = Hex.encode(token)

    /**
     * Reads the value of [TOKEN].
     *
     * @param text the value.
     * @return the token, or `null` if [text] is not the hexadecimal text of exactly [Limits.TOKEN_BYTES] bytes.
     * @since 1.0.0
     */
    public fun tokenOf(text: String): ByteString? {
        if (text.length != Limits.TOKEN_BYTES * 2) return null
        return Hex.decode(text).getOrNull()
    }

    /**
     * Writes [address] as the value of [ADDRESS].
     *
     * @param address the address.
     * @return its text.
     * @since 1.0.0
     */
    public fun addressText(address: IpcAddress): String = when (address) {
        is IpcAddress.Named -> scopeOf(address.scope) + address.name.value
        is IpcAddress.WindowsPipe -> PIPE + address.name
        is IpcAddress.UnixSocket -> UNIX + address.path
    }

    /**
     * Reads the value of [ADDRESS].
     *
     * @param text the value.
     * @return the address, or `null` if [text] is longer than [Limits.MAX_ADDRESS_LENGTH] or not an address that
     *   [addressText] writes.
     * @since 1.0.0
     */
    public fun addressOf(text: String): IpcAddress? {
        if (text.length > Limits.MAX_ADDRESS_LENGTH) return null
        val named = namedOf(text, USER, IpcScope.User) ?: namedOf(text, SYSTEM, IpcScope.System)
        return named ?: pipeOf(text) ?: socketOf(text)
    }

    private fun scopeOf(scope: IpcScope): String = when (scope) {
        IpcScope.User -> USER
        IpcScope.System -> SYSTEM
    }

    private fun namedOf(text: String, prefix: String, scope: IpcScope): IpcAddress? {
        val name = IpcName.parseOrNull(text.removePrefix(prefix))?.takeIf { _ -> text.startsWith(prefix) }
        return name?.let { found -> IpcAddress.Named(name = found, scope = scope) }
    }

    private fun pipeOf(text: String): IpcAddress? {
        val name = text.removePrefix(PIPE)
        val isPipe = text.startsWith(PIPE) && IpcAddress.WindowsPipe.isValid(name)
        return name.takeIf { _ -> isPipe }?.let(IpcAddress::WindowsPipe)
    }

    private fun socketOf(text: String): IpcAddress? {
        val path = FilePath.parseOrNull(text.removePrefix(UNIX))
        val isSocket = path != null && text.startsWith(UNIX) && IpcAddress.UnixSocket.isValid(path)
        return path?.takeIf { _ -> isSocket }?.let(IpcAddress::UnixSocket)
    }
}
