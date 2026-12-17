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

package com.davils.kaddon.manifest.resolution

import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.version.SemanticVersion

/**
 * An addon a host already holds, which a resolution keeps as it is.
 *
 * Immutable and thread-safe.
 *
 * @property id the id of the addon.
 * @property version its version.
 * @constructor Names an installed addon.
 * @since 1.0.0
 */
public class InstalledAddon(public val id: AddonId, public val version: SemanticVersion) {
    /**
     * Compares the id and the version.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same installed addon.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is InstalledAddon && other.id == id && other.version == version

    /**
     * Hashes the id and the version.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(id, version).hashCode()

    /**
     * Shows the id and the version, such as `com.acme.ledger@1.4.0`.
     *
     * @return the installed addon as text.
     * @since 1.0.0
     */
    override fun toString(): String = "$id@$version"
}
