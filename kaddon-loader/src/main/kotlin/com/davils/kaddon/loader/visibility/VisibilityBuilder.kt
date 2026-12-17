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

package com.davils.kaddon.loader.visibility

import com.davils.kaddon.core.Host
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder

/**
 * Describes the [Visibility] of the class spaces of a loader. Every value has a default.
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class VisibilityBuilder internal constructor() : ValidatingBuilder<Visibility>() {
    private var shared: SharedPackages? = null
    private var platform: PlatformAccess? = null

    override val subject: String get() = "visibility"

    /**
     * The class loader of the host, which serves the shared packages and nothing else; the class loader of
     * kaddon-core by default.
     *
     * @since 1.0.0
     */
    public var hostLoader: ClassLoader = Host::class.java.classLoader
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Declares the packages shared from [hostLoader]; [SharedPackages.DEFAULT] applies without this block.
     *
     * @param block the shared packages.
     * @since 1.0.0
     */
    public fun shared(block: SharedPackagesBuilder.() -> Unit) {
        shared = nested(SharedPackagesBuilder(), ::shared, block)
    }

    /**
     * Declares what is taken from the JDK; [PlatformAccess.DEFAULT] applies without this block.
     *
     * @param block the access to the JDK.
     * @since 1.0.0
     */
    public fun platform(block: PlatformAccessBuilder.() -> Unit) {
        platform = nested(PlatformAccessBuilder(), ::platform, block)
    }

    override fun assemble(): Visibility = Visibility(
        hostLoader = hostLoader,
        shared = shared ?: SharedPackages.DEFAULT,
        platform = platform ?: PlatformAccess.DEFAULT,
    )
}
