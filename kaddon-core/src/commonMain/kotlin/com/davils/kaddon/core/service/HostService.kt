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

import kotlin.reflect.KClass

/**
 * A service the application offers the addons of a host through [com.davils.kaddon.core.HostBuilder.service], such as a
 * store or a clock, made with [hostService] and usually held in a top-level value. An addon finds it through
 * [Services.find] only when it declared the [capability] and the [GrantPolicy] of the host grants it.
 *
 * This is least-authority API exposure, not a sandbox: it decides which objects an addon is handed, while code in the
 * same process can still reach whatever the runtime lets it reach. Code that cannot be trusted runs in a process of
 * its own.
 *
 * Immutable and thread-safe.
 *
 * @param T the instance of the service.
 * @property name the name of the service, lower-case labels separated by dots.
 * @property capability the capability an addon needs to be handed the service.
 * @property type the class of the instance, against which the registered instance is checked.
 * @since 1.0.0
 */
public class HostService<T : Any> @PublishedApi internal constructor(
    public val name: String,
    public val capability: Capability,
    public val type: KClass<T>,
) {
    /**
     * Shows the name and the capability.
     *
     * @return the service as text.
     * @since 1.0.0
     */
    override fun toString(): String = "HostService($name, capability=$capability)"
}
