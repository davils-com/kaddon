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

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.archive.verification.DigestAllowlist
import com.davils.kaddon.archive.verification.DigestPinning
import com.davils.kore.kheck.LogLevel

/**
 * The configuration of a client, which the client finds through `java.util.ServiceLoader` on its class path or module
 * path: the application puts one implementation next to the client, registered as a service of this interface. Without
 * one the client runs with [Default]; with more than one it refuses to run and ends without connecting, so no
 * configuration ever silently wins over another.
 *
 * Implementations run inside the client process, before the archive is loaded, and must be thread-safe.
 *
 * @since 1.0.0
 */
public interface ClientConfiguration {
    /**
     * The packages the class space of the addon shares with the client besides the defaults of `kaddon-loader` and
     * the channel packages of `kaddon-remote` and of this client, such as the API of the application the addon is
     * written against; empty by default. A name shares the package and every package below it.
     *
     * @since 1.0.0
     */
    public val sharedPackages: Set<String> get() = emptySet()

    /**
     * The lowest level of the log records that the client and its addon forward to the server; [LogLevel.Info] by
     * default. The server bounds them again and logs every forwarded record as untrusted text.
     *
     * @since 1.0.0
     */
    public val level: LogLevel get() = LogLevel.Info

    /**
     * Returns the verifier the client checks the archive with, after the protocol of `kaddon-remote` checked that the
     * archive arrived with the SHA-256 [digest] the server sent. The loader of the client refuses an archive this
     * verifier refuses, and the client then ends the session as failed.
     *
     * The default pins the archive to [digest]. That proves only that the client loads exactly the archive its server
     * sent and that it arrived whole; it adds no trust of its own, because the digest comes from the same server. It is
     * sound only when the server is trusted, verified the archive before sending it and reaches its client over an
     * address that only it and the client can use, as `kaddon-process-server` does. An application that wants a second,
     * independent check returns a verifier against its own trust anchors here, such as a `SignedArchiveVerifier`.
     *
     * @param digest the SHA-256 of the archive, as the server sent it.
     * @return the verifier.
     * @since 1.0.0
     */
    public fun verifier(digest: ArchiveDigest): ArchiveVerifier = DigestPinning(DigestAllowlist.of(setOf(digest)))

    /**
     * The configuration of a client that finds none: digest pinning, no shared package beyond the defaults and
     * forwarded records from [LogLevel.Info].
     *
     * @since 1.0.0
     */
    public companion object Default : ClientConfiguration {
        /**
         * Shows the configuration.
         *
         * @return `ClientConfiguration.Default`.
         * @since 1.0.0
         */
        override fun toString(): String = "ClientConfiguration.Default"
    }
}
