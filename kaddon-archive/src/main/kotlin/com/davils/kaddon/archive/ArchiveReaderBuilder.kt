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

package com.davils.kaddon.archive

import com.davils.kaddon.manifest.codec.JsonManifestCodec
import com.davils.kaddon.manifest.codec.ManifestCodec
import com.davils.konfetti.core.EventBus
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.kheck.Logger
import com.davils.krypt.primitive.Crypto

/**
 * Describes an [ArchiveReader] for [archiveReader]. Every value has a default.
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ArchiveReaderBuilder internal constructor() : ValidatingBuilder<ArchiveReader>() {
    private var limits: ArchiveLimits? = null

    override val subject: String get() = "archive reader"

    /**
     * The codec of the manifest of the addon; [JsonManifestCodec] by default.
     *
     * @since 1.0.0
     */
    public var codec: ManifestCodec = JsonManifestCodec()
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The crypto of krypt that digests the archives; the default environment of krypt by default.
     *
     * @since 1.0.0
     */
    public var crypto: Crypto = Crypto()
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The event bus the reader publishes [ArchiveEvent]s to, such as the one of the host; `null`, the default, for
     * none.
     *
     * @since 1.0.0
     */
    public var events: EventBus? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The logger of the reader; [Logger.None] by default.
     *
     * @since 1.0.0
     */
    public var logger: Logger = Logger.None
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Declares the limits of the reader; every limit has a default, and [ArchiveLimits.DEFAULT] applies without this
     * block.
     *
     * @param block the limits.
     * @since 1.0.0
     */
    public fun limits(block: LimitsBuilder.() -> Unit) {
        limits = nested(LimitsBuilder(), ::limits, block)
    }

    override fun assemble(): ArchiveReader = ArchiveReader(
        limits = limits ?: ArchiveLimits.DEFAULT,
        codec = codec,
        crypto = crypto,
        events = events,
        logger = logger,
    )
}
