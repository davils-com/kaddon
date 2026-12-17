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

package com.davils.kaddon.loader

import com.davils.kaddon.archive.ArchiveReader
import com.davils.kaddon.archive.archiveReader
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.core.Host
import com.davils.kaddon.loader.internal.MissingVerifier
import com.davils.kaddon.loader.visibility.Visibility
import com.davils.kaddon.loader.visibility.VisibilityBuilder
import com.davils.kaddon.manifest.Isolation
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.kheck.Logger

/**
 * Describes an [ArchiveLoader] for [archiveLoader]. The [verifier] is required; every other value has a default.
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ArchiveLoaderBuilder internal constructor(private val host: Host) : ValidatingBuilder<ArchiveLoader>() {
    private var visibility: Visibility? = null
    private var timeouts: Timeouts? = null

    override val subject: String get() = "archive loader"

    /**
     * The verifier of every archive; required, without a default that accepts every archive. Use
     * [com.davils.kaddon.archive.verification.ArchiveVerifiers.unverified] to skip verification on record.
     *
     * @since 1.0.0
     */
    public var verifier: ArchiveVerifier? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The reader of every archive, with its limits; by default a reader with the default limits that publishes on the
     * event bus of the host and logs to [logger].
     *
     * @since 1.0.0
     */
    public var reader: ArchiveReader? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The logger of the loader; [Logger.None] by default.
     *
     * @since 1.0.0
     */
    public var logger: Logger = Logger.None
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The isolation the loader gives; [Isolation.InProcess] by default, which refuses an archive that asks for a
     * process of its own. Set [Isolation.Process] only in a loader that runs inside an addon process of its own, such
     * as the client of `kaddon-process-client`; in the process of the application it would run code the archive meant
     * to keep out of it.
     *
     * @since 1.0.0
     */
    public var isolation: Isolation = Isolation.InProcess
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Declares what the class spaces see; the defaults of [VisibilityBuilder] apply without this block.
     *
     * @param block the visibility.
     * @since 1.0.0
     */
    public fun visibility(block: VisibilityBuilder.() -> Unit) {
        visibility = nested(VisibilityBuilder(), ::visibility, block)
    }

    /**
     * Declares how long a released class space is watched; [Timeouts.DEFAULT] applies without this block.
     *
     * @param block the timeouts.
     * @since 1.0.0
     */
    public fun timeouts(block: TimeoutsBuilder.() -> Unit) {
        timeouts = nested(TimeoutsBuilder(), ::timeouts, block)
    }

    override fun assemble(): ArchiveLoader = ArchiveLoader(
        host = host,
        verifier = verifier ?: MissingVerifier,
        reader = reader ?: defaultReader(),
        visibility = visibility ?: VisibilityBuilder().build(),
        timeouts = timeouts ?: Timeouts.DEFAULT,
        isolation = isolation,
        logger = logger,
    )

    private fun defaultReader(): ArchiveReader {
        val events = host.events
        val logged = logger
        return archiveReader {
            this.events = events
            logger = logged
        }
    }
}
