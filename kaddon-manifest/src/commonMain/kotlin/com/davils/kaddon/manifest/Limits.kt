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

package com.davils.kaddon.manifest

import com.davils.kaddon.core.Limits as CoreLimits

/**
 * The hard limits of manifests and of the resolver, checked before the work grows with the input.
 *
 * @since 1.0.0
 */
public object Limits {
    /**
     * The most bytes of an encoded manifest: 64 KiB.
     *
     * @since 1.0.0
     */
    public const val MAX_BYTES: Int = 65_536

    /**
     * The deepest nesting of arrays and objects in an encoded manifest.
     *
     * @since 1.0.0
     */
    public const val MAX_DEPTH: Int = 8

    /**
     * The most elements of one array and the most members of one object of an encoded manifest, and the most
     * dependencies, exports and capabilities of one manifest.
     *
     * @since 1.0.0
     */
    public const val MAX_ENTRIES: Int = 256

    /**
     * The longest text of an encoded manifest, in UTF-16 code units, before the limit of its member applies.
     *
     * @since 1.0.0
     */
    public const val MAX_STRING_LENGTH: Int = 1_024

    /**
     * The longest name of an addon and of a vendor, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_NAME_LENGTH: Int = 128

    /**
     * The longest description of an addon, in UTF-16 code units.
     *
     * @since 1.0.0
     */
    public const val MAX_DESCRIPTION_LENGTH: Int = 1_024

    /**
     * The longest license expression, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_LICENSE_LENGTH: Int = 256

    /**
     * The longest address of a vendor, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_URL_LENGTH: Int = 512

    /**
     * The longest class name of an entry point and the longest name of an exported package, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_JAVA_NAME_LENGTH: Int = 512

    /**
     * The most candidates and the most installed addons one resolution takes, the most addons of one host.
     *
     * @since 1.0.0
     */
    public const val MAX_CANDIDATES: Int = CoreLimits.MAX_ADDONS
}
