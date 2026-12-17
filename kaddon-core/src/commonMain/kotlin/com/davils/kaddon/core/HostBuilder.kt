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

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonOrigin
import com.davils.kaddon.core.addon.SettingsProvider
import com.davils.kaddon.core.internal.Installation
import com.davils.kaddon.core.internal.Offered
import com.davils.kaddon.core.internal.Offering
import com.davils.kaddon.core.service.GrantPolicy
import com.davils.kaddon.core.service.HostService
import com.davils.knot.shutdown.Shutdown
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.violation.ViolationPath
import com.davils.kore.kheck.Logger

/**
 * Describes a host for [kaddon]: its identity, its telemetry, its timeouts and limits, the settings and services it
 * hands its addons and the addons it starts with.
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class HostBuilder internal constructor(private val instance: UuidV7) : ValidatingBuilder<HostConfiguration>() {
    private var identity: HostIdentity? = null
    private var isIdentityDeclared: Boolean = false
    private var telemetry: Telemetry? = null
    private var timeouts: Timeouts? = null
    private var limits: HostLimits? = null
    private var settings: SettingsProvider = SettingsProvider.Empty
    private var grants: GrantPolicy = GrantPolicy.DenyAll
    private val services: MutableList<Offered<*>> = mutableListOf()
    private val addons: MutableList<Installation<*, *>> = mutableListOf()

    override val subject: String get() = "host"

    /**
     * The coordinated shutdown the host registers its tasks with; `null`, the default, for one of its own. Two hosts
     * of the same name cannot share one shutdown.
     *
     * @since 1.0.0
     */
    public var shutdown: Shutdown? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The logger of the host, of the shutdown and of the failure handler it creates, and the root of the loggers of its
     * addons; [Logger.None] by default.
     *
     * @since 1.0.0
     */
    public var logger: Logger = Logger.None
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Declares the identity of the host; required.
     *
     * @param block the identity.
     * @since 1.0.0
     */
    public fun identity(block: HostIdentityBuilder.() -> Unit) {
        isIdentityDeclared = true
        identity = nested(HostIdentityBuilder(instance), ::identity, block)
    }

    /**
     * Declares the telemetry of the host; every value has a default.
     *
     * @param block the telemetry.
     * @since 1.0.0
     */
    public fun telemetry(block: TelemetryBuilder.() -> Unit) {
        telemetry = nested(TelemetryBuilder(), ::telemetry, block)
    }

    /**
     * Declares the timeouts of the addons; every value has a default.
     *
     * @param block the timeouts.
     * @since 1.0.0
     */
    public fun timeouts(block: TimeoutsBuilder.() -> Unit) {
        timeouts = nested(TimeoutsBuilder(), ::timeouts, block)
    }

    /**
     * Declares the limits of the host; every value has a default.
     *
     * @param block the limits.
     * @since 1.0.0
     */
    public fun limits(block: LimitsBuilder.() -> Unit) {
        limits = nested(LimitsBuilder(), ::limits, block)
    }

    /**
     * Hands every addon its settings through [provider]; [SettingsProvider.Empty] by default.
     *
     * @param provider the provider, code of the application.
     * @since 1.0.0
     */
    public fun settings(provider: SettingsProvider) {
        checkOpen()
        settings = provider
    }

    /**
     * Decides through [policy] which capabilities the addons hold; [GrantPolicy.DenyAll] by default.
     *
     * @param policy the policy, code of the application, asked contained.
     * @since 1.0.0
     */
    public fun grants(policy: GrantPolicy) {
        checkOpen()
        grants = policy
    }

    /**
     * Offers [service] with [instance] to the addons that hold its capability. A second service of the same name and
     * more than [Limits.MAX_SERVICES] services are refused under `services`.
     *
     * This is least-authority API exposure, not a sandbox; see [HostService].
     *
     * @param T the instance of the service.
     * @param service the service.
     * @param instance its instance.
     * @since 1.0.0
     */
    public fun <T : Any> service(service: HostService<T>, instance: T) {
        checkOpen()
        if (services.size > Limits.MAX_SERVICES) return
        services += Offered(service = service, instance = instance)
    }

    /**
     * Installs [addon] from [origin] with the configuration [configure] sets, which is validated at once; its
     * problems are reported under `addons["<id>"]`. The setup of the addon runs when the description is built, within
     * [origin]. A host built from this description owns [origin] and releases it once the addon was withdrawn.
     *
     * @param B the builder of the configuration.
     * @param C the validated configuration.
     * @param I the instance the addon provides.
     * @param addon the addon.
     * @param origin where the addon comes from; [AddonOrigin.Code] by default.
     * @param configure sets the configuration of the addon.
     * @since 1.0.0
     */
    public fun <B : ValidatingBuilder<C>, C : Validatable, I : Any> install(
        addon: Addon<B, C, I>,
        origin: AddonOrigin = AddonOrigin.Code,
        configure: B.() -> Unit = {},
    ) {
        checkOpen()
        val builder = addon.configuration()
        builder.configure()
        val report = builder.validate()
        adopt(report.violations, ViolationPath.named(::addons).key(addon.id.value))
        if (!report.isValid) return
        addons += Installation(addon = addon, configuration = builder.build(), origin = origin)
    }

    override fun assemble(): HostConfiguration = HostConfiguration(
        declaredIdentity = identity,
        isIdentityDeclared = isIdentityDeclared,
        telemetry = telemetry ?: TelemetryBuilder().build(),
        timeouts = timeouts ?: TimeoutsBuilder().build(),
        limits = limits ?: LimitsBuilder().build(),
        shutdown = shutdown,
        logger = logger,
        settings = settings,
        offering = Offering(grants = grants, services = services.toList()),
        installations = addons.toList(),
    )
}
