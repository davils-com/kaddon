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

package com.davils.kaddon.core

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.SettingsProvider
import com.davils.kaddon.core.internal.Assembly
import com.davils.kaddon.core.internal.Installation
import com.davils.kaddon.core.internal.Member
import com.davils.kaddon.core.internal.Offered
import com.davils.kaddon.core.internal.Offering
import com.davils.kaddon.core.internal.Problem
import com.davils.kaddon.core.service.GrantPolicy
import com.davils.knot.shutdown.Shutdown
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.kheck.Logger

/**
 * The validated description of a host, as [HostBuilder] assembles it: the identity, the telemetry, the timeouts, the
 * limits, the shutdown, the logger, the settings and the installed addons in the order they start.
 *
 * Immutable and thread-safe.
 *
 * @property telemetry the telemetry of the host.
 * @property timeouts the timeouts of the addons.
 * @property limits the limits of the host.
 * @property shutdown the shutdown the host registers with, or null for one of its own.
 * @property logger the logger of the host and the root of the loggers of its addons.
 * @property settings the provider of the settings of the addons.
 * @since 1.0.0
 */
public class HostConfiguration internal constructor(
    private val declaredIdentity: HostIdentity?,
    private val isIdentityDeclared: Boolean,
    public val telemetry: Telemetry,
    public val timeouts: Timeouts,
    public val limits: HostLimits,
    public val shutdown: Shutdown?,
    public val logger: Logger,
    public val settings: SettingsProvider,
    offering: Offering,
    installations: List<Installation<*, *>>,
) : Validatable {
    private val count: Int = installations.size

    internal val services: List<Offered<*>> = offering.services

    /**
     * The policy that decides which capabilities the addons hold.
     *
     * @since 1.0.0
     */
    public val grants: GrantPolicy = offering.grants

    private val assembly: Assembly? = declaredIdentity?.takeIf { count <= limits.addons }?.let { found ->
        val recorded = installations.map { installation -> installation.record(found) }
        Assembly(candidates = recorded, existing = emptyList(), limits = limits, isComplete = true)
    }

    internal val order: List<Member<*, *>> = assembly?.order.orEmpty()

    private val addons: Map<AddonId, List<Problem>> = assembly?.problems.orEmpty()

    /**
     * The identity of the host.
     *
     * @since 1.0.0
     */
    public val identity: HostIdentity
        get() = checkNotNull(declaredIdentity) { "Only a valid configuration is handed out" }

    /**
     * The ids of the installed addons, in the order they start.
     *
     * @since 1.0.0
     */
    public val addonIds: List<AddonId>
        get() = order.map { member -> member.id }

    override fun ValidationScope.validate() {
        if (!isIdentityDeclared) fail(::identity, "is required", ViolationCodes.MISSING_IDENTITY)
        if (count > limits.addons) {
            fail(::addons, "must be at most ${limits.addons}, but are $count", ViolationCodes.TOO_MANY_ADDONS)
        }
        if (services.size > Limits.MAX_SERVICES) {
            fail(::services, "must be at most ${Limits.MAX_SERVICES}", ViolationCodes.TOO_MANY_SERVICES)
        }
        val repeated = services.groupBy { offered -> offered.name }.filterValues { found -> found.size > 1 }
        each(::services, repeated) { _ -> fail("is offered more than once", ViolationCodes.DUPLICATE_SERVICE) }
        val byKey = addons.mapKeys { (id, _) -> id.value }
        each(::addons, byKey) { problems -> problems.forEach { problem -> fail(problem.message, problem.code) } }
    }

    /**
     * Shows the identity and the ids of the addons.
     *
     * @return the configuration as text.
     * @since 1.0.0
     */
    override fun toString(): String {
        val shown: Any = declaredIdentity ?: MISSING
        return "HostConfiguration(identity=$shown, addons=$addonIds)"
    }

    private companion object {
        private const val MISSING: String = "missing"
    }
}
