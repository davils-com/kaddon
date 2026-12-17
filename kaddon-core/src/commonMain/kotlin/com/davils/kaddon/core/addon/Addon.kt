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
import kotlin.reflect.safeCast

/**
 * An addon of a host, in the manner of a plugin of Ktor: an id, a validated configuration and a setup that declares
 * what the addon needs, offers and does, made with [createAddon] and installed with
 * [com.davils.kaddon.core.HostBuilder.install] or loaded with [com.davils.kaddon.core.Host.load].
 *
 * An addon is also the key under which its instance is found: other addons name it in [AddonSetup.requires],
 * [AddonSetup.optional] and [AddonLookup.find]. The instance is checked against the class [createAddon] recorded
 * whenever it is handed out, so no addon ever receives an instance of another type. An addon is declared once, as a
 * top-level value; two addons with the same [id] are refused by a host.
 *
 * Immutable and thread-safe.
 *
 * @param B the builder of the configuration.
 * @param C the validated configuration.
 * @param I the instance the addon provides once it started.
 * @property id the id of the addon, unique within a host.
 * @param type the class of the instance, against which every instance handed out is checked.
 * @param configuration creates a new builder of the configuration for every installation.
 * @param setup declares what the addon needs, offers and does.
 * @since 1.0.0
 */
public class Addon<B : ValidatingBuilder<C>, C : Validatable, I : Any> internal constructor(
    public val id: AddonId,
    internal val type: KClass<I>,
    internal val configuration: () -> B,
    internal val setup: AddonSetup<C, I>.() -> Unit,
) {
    internal fun instanceOf(value: Any?): I? = type.safeCast(value)

    /**
     * Shows the id of the addon.
     *
     * @return the addon as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Addon($id)"
}
