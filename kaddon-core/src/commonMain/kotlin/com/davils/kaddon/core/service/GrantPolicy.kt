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

import com.davils.kaddon.core.addon.AddonId

/**
 * Decides which capabilities an addon holds. A host asks it, contained, every time an addon looks up a service; a
 * policy that fails denies. [DenyAll] is the default of every host.
 *
 * Implementations are thread-safe and answer quickly, since every lookup asks them.
 *
 * @since 1.0.0
 */
public fun interface GrantPolicy {
    /**
     * Tells whether [addon] holds [capability].
     *
     * @param addon the addon.
     * @param capability the capability.
     * @return whether the capability is granted.
     * @since 1.0.0
     */
    public fun grants(addon: AddonId, capability: Capability): Boolean

    /**
     * The policies every application can use.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The policy that grants nothing.
         *
         * @since 1.0.0
         */
        public val DenyAll: GrantPolicy = GrantPolicy { _, _ -> false }

        /**
         * Creates a policy that grants exactly what [block] allows.
         * ```
         * val policy = GrantPolicy.of {
         *     allow(AddonId("com.acme.billing"), Capability("storage.read"))
         * }
         * ```
         *
         * @param block the grants, at most [com.davils.kaddon.core.Limits.MAX_GRANTS].
         * @return the policy, immutable and thread-safe.
         * @throws IllegalArgumentException when [block] allows more than [com.davils.kaddon.core.Limits.MAX_GRANTS]
         *   grants.
         * @since 1.0.0
         */
        public fun of(block: GrantPolicyBuilder.() -> Unit): GrantPolicy {
            val builder = GrantPolicyBuilder()
            builder.block()
            return builder.build()
        }
    }
}
