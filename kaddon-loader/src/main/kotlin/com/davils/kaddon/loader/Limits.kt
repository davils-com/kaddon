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

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * The hard limits of loading addon archives into class spaces, checked before any work that grows with them.
 *
 * @since 1.0.0
 */
public object Limits {
    /**
     * The most packages a [com.davils.kaddon.loader.visibility.SharedPackages] or a
     * [com.davils.kaddon.loader.visibility.PlatformAccess] names, defaults included.
     *
     * @since 1.0.0
     */
    public const val MAX_PACKAGES: Int = 256

    /**
     * The most modules a [com.davils.kaddon.loader.visibility.PlatformAccess] denies, defaults included.
     *
     * @since 1.0.0
     */
    public const val MAX_MODULES: Int = 128

    /**
     * The longest name of a class, a package or a module, in UTF-16 code units; a longer name of a class is denied.
     *
     * @since 1.0.0
     */
    public const val MAX_NAME_LENGTH: Int = 1_024

    /**
     * The most [LoaderEvent.Denied] events one class space publishes; every further denial is only counted.
     *
     * @since 1.0.0
     */
    public const val MAX_DENIAL_EVENTS: Int = 16

    /**
     * The most UTF-16 code units of the escaped name of a class or a package that an event or a failure shows.
     *
     * @since 1.0.0
     */
    public const val MAX_SHOWN_NAME_LENGTH: Int = 128

    /**
     * The longest time a released class space may stay reachable before it is reported: one hour.
     *
     * @since 1.0.0
     */
    public val MAX_RELEASE_TIMEOUT: Duration = 1.hours
}
