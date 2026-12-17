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

package com.davils.kaddon.core

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder

/**
 * Describes the limits of a host. Each limit lies between 1 and its hard maximum in [Limits].
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class LimitsBuilder internal constructor() : ValidatingBuilder<HostLimits>() {
    override val subject: String get() = "limits"

    /**
     * The most addons the host holds at a time, at most [Limits.MAX_ADDONS]; [DEFAULT_ADDONS] by default.
     *
     * @since 1.0.0
     */
    public var addons: Int = DEFAULT_ADDONS
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most interceptors one pipeline runs, at most [Limits.MAX_INTERCEPTORS]; [DEFAULT_INTERCEPTORS] by default.
     *
     * @since 1.0.0
     */
    public var interceptors: Int = DEFAULT_INTERCEPTORS
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most extensions one extension point holds, at most [Limits.MAX_EXTENSIONS]; [DEFAULT_EXTENSIONS] by default.
     *
     * @since 1.0.0
     */
    public var extensions: Int = DEFAULT_EXTENSIONS
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): HostLimits =
        HostLimits(addons = addons, interceptors = interceptors, extensions = extensions)

    /**
     * The defaults of the limits.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default limit of addons, 256.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_ADDONS: Int = 256

        /**
         * The default limit of interceptors of one pipeline, 64.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_INTERCEPTORS: Int = 64

        /**
         * The default limit of extensions of one point, 1024.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_EXTENSIONS: Int = 1_024
    }
}
