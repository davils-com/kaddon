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

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The stable codes of the violations the description of an [ArchiveLoader] reports. Their values never change once
 * released.
 *
 * @since 1.0.0
 */
public object ViolationCodes {
    /**
     * The loader names no verifier; there is no default that accepts every archive.
     *
     * @since 1.0.0
     */
    public val MISSING_VERIFIER: ViolationCode = ViolationCode("kaddon.loader.missing-verifier")

    /**
     * A timeout is not positive, longer than [Limits.MAX_RELEASE_TIMEOUT] or, for the poll, longer than the release.
     *
     * @since 1.0.0
     */
    public val INVALID_TIMEOUT: ViolationCode = ViolationCode("kaddon.loader.invalid-timeout")

    /**
     * The name of a package or a module is no sequence of Java identifiers separated by dots of at most
     * [Limits.MAX_NAME_LENGTH] characters.
     *
     * @since 1.0.0
     */
    public val INVALID_NAME: ViolationCode = ViolationCode("kaddon.loader.invalid-name")

    /**
     * More packages or modules are named than [Limits.MAX_PACKAGES] or [Limits.MAX_MODULES] allow.
     *
     * @since 1.0.0
     */
    public val TOO_MANY_NAMES: ViolationCode = ViolationCode("kaddon.loader.too-many-names")
}
