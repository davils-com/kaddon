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

package com.davils.kaddon.core.addon

import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.validation.Validatable
import kotlin.reflect.KClass

/**
 * Creates an addon with a configuration, in the manner of `createApplicationPlugin` of Ktor.
 *
 * ```
 * val Billing = createAddon<BillingBuilder, BillingConfiguration, Billing>(
 *     id = "com.acme.billing",
 *     configuration = ::BillingBuilder,
 * ) {
 *     val ledger = requires(Ledger)
 *     start { Billing(configuration.currency, ledger.get()) }
 * }
 * ```
 *
 * [configuration] is called once for every installation, so that every installation gets a builder of its own. The
 * class of [I] is recorded, and every instance the addon hands out is checked against it.
 *
 * @param B the builder of the configuration.
 * @param C the validated configuration.
 * @param I the instance the addon provides, a class or an interface.
 * @param id the id of the addon, an [AddonId] such as `com.acme.billing`.
 * @param configuration creates a new builder of the configuration.
 * @param setup declares what the addon needs, offers and does.
 * @return the addon.
 * @throws IllegalArgumentException when [id] is no [AddonId].
 * @since 1.0.0
 */
public inline fun <B : ValidatingBuilder<C>, C : Validatable, reified I : Any> createAddon(
    id: String,
    noinline configuration: () -> B,
    noinline setup: AddonSetup<C, I>.() -> Unit,
): Addon<B, C, I> = addonOf(id = id, type = I::class, configuration = configuration, setup = setup)

/**
 * Creates an addon without a configuration.
 *
 * ```
 * val Clock = createAddon<WallClock>(id = "com.acme.clock") {
 *     start { WallClock(clock) }
 * }
 * ```
 *
 * @param I the instance the addon provides, a class or an interface.
 * @param id the id of the addon, an [AddonId] such as `com.acme.clock`.
 * @param setup declares what the addon needs, offers and does.
 * @return the addon.
 * @throws IllegalArgumentException when [id] is no [AddonId].
 * @since 1.0.0
 */
public inline fun <reified I : Any> createAddon(
    id: String,
    noinline setup: AddonSetup<Unconfigured, I>.() -> Unit,
): Addon<UnconfiguredBuilder, Unconfigured, I> = addonOf(
    id = id,
    type = I::class,
    configuration = ::UnconfiguredBuilder,
    setup = setup,
)

@PublishedApi
internal fun <B : ValidatingBuilder<C>, C : Validatable, I : Any> addonOf(
    id: String,
    type: KClass<I>,
    configuration: () -> B,
    setup: AddonSetup<C, I>.() -> Unit,
): Addon<B, C, I> = Addon(id = AddonId(id), type = type, configuration = configuration, setup = setup)
