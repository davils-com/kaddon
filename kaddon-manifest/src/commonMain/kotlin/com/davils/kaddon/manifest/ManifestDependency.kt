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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.version.SemanticVersionRange

/**
 * A dependency of a packaged addon on another addon, in a range of its versions.
 *
 * Immutable and thread-safe.
 *
 * @property id the addon depended on.
 * @property range the versions of it the addon works with.
 * @property isOptional whether the addon also works without it; when it is there, its version must lie in [range]
 *   all the same.
 * @since 1.0.0
 */
public class ManifestDependency internal constructor(
    public val id: AddonId,
    public val range: SemanticVersionRange,
    public val isOptional: Boolean,
) {
    /**
     * Compares the addon, the range and whether it is optional.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same dependency.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is ManifestDependency && other.id == id && other.range == range && other.isOptional == isOptional

    /**
     * Hashes the addon, the range and whether it is optional.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(id, range, isOptional).hashCode()

    /**
     * Shows the addon, the range and whether it is optional, such as `com.acme.ledger [1.0.0,2.0.0-0)`.
     *
     * @return the dependency as text.
     * @since 1.0.0
     */
    override fun toString(): String = "$id $range" + OPTIONAL.takeIf { isOptional }.orEmpty()

    private companion object {
        private const val OPTIONAL: String = " (optional)"
    }
}
