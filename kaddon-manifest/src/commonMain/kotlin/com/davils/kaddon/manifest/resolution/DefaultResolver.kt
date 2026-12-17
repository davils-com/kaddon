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

import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.Limits
import com.davils.kaddon.manifest.internal.Selection
import com.davils.kore.core.version.SemanticVersion

/**
 * The resolver of Kaddon: the highest version of every addon that works with the host and with every other addon
 * selected, in a deterministic order.
 *
 * It refuses more than [Limits.MAX_CANDIDATES] candidates or installed addons, then every duplicate, every candidate
 * whose `host` range does not hold [host] and every candidate whose `api` range does not hold `api`. Among the rest it
 * selects the highest version of every id and repeats until nothing changes:
 *
 * - A candidate that requires an addon that is neither installed nor left, or that depends on an installed addon
 *   outside its range, is refused, and with it, in the next round, every candidate that requires it.
 * - When candidates require each other in a cycle through the selected versions, the one with the smallest id that
 *   has a lower version left is refused in its version, and if none has, every candidate in the cycle is refused. An
 *   optional dependency closes no cycle.
 * - When the selected version of an addon lies outside a range that a selected candidate names for it, the highest
 *   lower version that lies in every such range is selected instead. When no version does, the highest version stays
 *   and every candidate whose range excludes it is refused in that version and falls back to its next lower version.
 *
 * The order of [Resolution.selected] places every addon after the addons it requires, and among the addons that are
 * ready the one with the smallest id first. An optional dependency never orders anything and refuses nothing when it
 * is not there; one that is there must lie in its range like any other. Versions are compared under [com.davils.kore.core.version.PreReleasePolicy.SameCoreOnly].
 * Capabilities are reported in [Resolution.capabilities] and never decided here.
 *
 * The result depends only on the content of its arguments, never on their order. Every round refuses at least one
 * version, so the work is bounded by the number of candidates times the number of their dependencies.
 *
 * Stateless and thread-safe.
 *
 * @constructor Creates the resolver.
 * @since 1.0.0
 */
public class DefaultResolver : Resolver {
    /**
     * Selects among [candidates] the addons to load next to [installed], as the class describes.
     *
     * @param candidates the manifests of the addons that could be loaded, at most [Limits.MAX_CANDIDATES].
     * @param installed the addons the host holds already, each id once, at most [Limits.MAX_CANDIDATES].
     * @param host the version of the application that embeds Kaddon, or `null` if it has none.
     * @param api the version of the API of Kaddon of the host.
     * @return the selection and the problems.
     * @since 1.0.0
     */
    override fun resolve(
        candidates: List<AddonManifest>,
        installed: List<InstalledAddon>,
        host: SemanticVersion?,
        api: SemanticVersion,
    ): Resolution {
        val count = maxOf(a = candidates.size, b = installed.size)
        if (count > Limits.MAX_CANDIDATES) {
            val problem = ResolutionProblem.TooMany(count = count, limit = Limits.MAX_CANDIDATES)
            return Resolution(selected = emptyList(), problems = listOf(problem))
        }
        val selection = Selection(candidates = candidates, installed = installed, host = host, api = api)
        return Resolution(selected = selection.order, problems = selection.problems)
    }

    /**
     * Shows the resolver.
     *
     * @return `DefaultResolver`.
     * @since 1.0.0
     */
    override fun toString(): String = "DefaultResolver"
}
