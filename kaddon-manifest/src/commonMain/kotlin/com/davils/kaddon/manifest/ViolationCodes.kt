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

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The codes of the violations of a manifest. Their values never change once released.
 *
 * @since 1.0.0
 */
public object ViolationCodes {
    /**
     * The id of the addon or of a dependency is no [com.davils.kaddon.core.addon.AddonId].
     *
     * @since 1.0.0
     */
    public val INVALID_ID: ViolationCode = ViolationCode("kaddon.manifest.invalid-id")

    /**
     * The version of the addon is no semantic version.
     *
     * @since 1.0.0
     */
    public val INVALID_VERSION: ViolationCode = ViolationCode("kaddon.manifest.invalid-version")

    /**
     * A range of versions cannot be read, holds no version or does not read back from its own text.
     *
     * @since 1.0.0
     */
    public val INVALID_RANGE: ViolationCode = ViolationCode("kaddon.manifest.invalid-range")

    /**
     * The isolation names no [Isolation].
     *
     * @since 1.0.0
     */
    public val INVALID_ISOLATION: ViolationCode = ViolationCode("kaddon.manifest.invalid-isolation")

    /**
     * A capability is no [com.davils.kaddon.core.service.Capability].
     *
     * @since 1.0.0
     */
    public val INVALID_CAPABILITY: ViolationCode = ViolationCode("kaddon.manifest.invalid-capability")

    /**
     * A name or a description is blank, longer than its limit in [Limits] or holds a character that is not shown
     * as it is, such as a control character.
     *
     * @since 1.0.0
     */
    public val INVALID_TEXT: ViolationCode = ViolationCode("kaddon.manifest.invalid-text")

    /**
     * The license is no SPDX license expression of at most [Limits.MAX_LICENSE_LENGTH] characters.
     *
     * @since 1.0.0
     */
    public val INVALID_LICENSE: ViolationCode = ViolationCode("kaddon.manifest.invalid-license")

    /**
     * The address of the vendor is no `https` address of at most [Limits.MAX_URL_LENGTH] visible ASCII characters.
     *
     * @since 1.0.0
     */
    public val INVALID_URL: ViolationCode = ViolationCode("kaddon.manifest.invalid-url")

    /**
     * The entry point is no binary class name of at most [Limits.MAX_JAVA_NAME_LENGTH] characters.
     *
     * @since 1.0.0
     */
    public val INVALID_ENTRY: ViolationCode = ViolationCode("kaddon.manifest.invalid-entry")

    /**
     * An exported package is no package name of at most [Limits.MAX_JAVA_NAME_LENGTH] characters or lies below
     * `java`, `javax`, `kotlin` or `kotlinx`.
     *
     * @since 1.0.0
     */
    public val INVALID_EXPORT: ViolationCode = ViolationCode("kaddon.manifest.invalid-export")

    /**
     * A package is exported more than once.
     *
     * @since 1.0.0
     */
    public val DUPLICATE_EXPORT: ViolationCode = ViolationCode("kaddon.manifest.duplicate-export")

    /**
     * An addon is named by more than one dependency.
     *
     * @since 1.0.0
     */
    public val DUPLICATE_DEPENDENCY: ViolationCode = ViolationCode("kaddon.manifest.duplicate-dependency")

    /**
     * A capability is declared more than once.
     *
     * @since 1.0.0
     */
    public val DUPLICATE_CAPABILITY: ViolationCode = ViolationCode("kaddon.manifest.duplicate-capability")

    /**
     * The addon depends on itself.
     *
     * @since 1.0.0
     */
    public val SELF_DEPENDENCY: ViolationCode = ViolationCode("kaddon.manifest.self-dependency")

    /**
     * The manifest declares more than [Limits.MAX_ENTRIES] dependencies, exports or capabilities.
     *
     * @since 1.0.0
     */
    public val TOO_MANY_ENTRIES: ViolationCode = ViolationCode("kaddon.manifest.too-many-entries")
}
