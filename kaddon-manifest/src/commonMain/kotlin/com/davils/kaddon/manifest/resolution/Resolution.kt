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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.manifest.resolution

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.collection.immutableMap

/**
 * The result of a [Resolver]: the candidates to load, in the order to load them, and why the others were refused.
 *
 * Immutable and thread-safe.
 *
 * @since 1.0.0
 */
public class Resolution internal constructor(selected: List<AddonManifest>, problems: List<ResolutionProblem>) {
    /**
     * The selected candidates, at most one per id, each after the candidates it depends on and otherwise sorted by id.
     *
     * @since 1.0.0
     */
    public val selected: List<AddonManifest> = selected.immutableList()

    /**
     * Why candidates were refused, sorted by id and version: every duplicate, and for every id of which no candidate
     * was selected the reason of each of its candidates that was refused.
     *
     * @since 1.0.0
     */
    public val problems: List<ResolutionProblem> = problems.immutableList()

    /**
     * The capabilities the selected candidates use, by id, for the grant policy of the host to decide on; a resolution
     * grants nothing.
     *
     * @since 1.0.0
     */
    public val capabilities: Map<AddonId, Set<Capability>> = capabilitiesOf(this.selected)

    /**
     * Whether no candidate was refused.
     *
     * @since 1.0.0
     */
    public val isComplete: Boolean get() = problems.isEmpty()

    /**
     * Compares the selection and the problems.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same resolution.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is Resolution && other.selected == selected && other.problems == problems

    /**
     * Hashes the selection and the problems.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(selected, problems).hashCode()

    /**
     * Shows the selection and the number of problems.
     *
     * @return the resolution as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Resolution(selected=$selected, problems=${problems.size})"

    private companion object {
        private fun capabilitiesOf(selected: List<AddonManifest>): Map<AddonId, Set<Capability>> {
            val using = selected.filter { manifest -> manifest.capabilities.isNotEmpty() }
            val byId = using.associate { manifest -> manifest.id to manifest.capabilities }
            return byId.immutableMap()
        }
    }
}
