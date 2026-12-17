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

package com.davils.kaddon.core.service

import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.internal.Grants
import com.davils.kore.core.annotation.DavilsDsl

/**
 * Describes the grants of a policy, as [GrantPolicy.of] hands it out.
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class GrantPolicyBuilder internal constructor() {
    private val grants: MutableSet<Pair<AddonId, Capability>> = linkedSetOf()

    /**
     * Grants [capability] to [addon]; granting it twice changes nothing.
     *
     * @param addon the addon.
     * @param capability the capability.
     * @throws IllegalArgumentException when the policy would hold more than [Limits.MAX_GRANTS] grants.
     * @since 1.0.0
     */
    public fun allow(addon: AddonId, capability: Capability) {
        val grant = addon to capability
        require(grant in grants || grants.size < Limits.MAX_GRANTS) { TOO_MANY }
        grants += grant
    }

    internal fun build(): GrantPolicy = Grants(granted = grants.toSet())

    private companion object {
        private const val TOO_MANY: String = "A grant policy holds at most ${Limits.MAX_GRANTS} grants"
    }
}
