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

/**
 * The services of the host as one addon sees them, through [com.davils.kaddon.core.addon.AddonContext.services].
 *
 * Thread-safe.
 *
 * @since 1.0.0
 */
public interface Services {
    /**
     * Hands out the instance of [service] when the host offers it, this addon declared its capability with
     * [com.davils.kaddon.core.addon.AddonSetup.uses] and the [GrantPolicy] of the host grants it; the capability and
     * the class are those the host registered the service with. A refusal is published as [ServiceEvent.Denied].
     *
     * @param T the instance of the service.
     * @param service the service.
     * @return the instance, or null when the host does not offer it, offers it with another class or does not grant it.
     * @since 1.0.0
     */
    public fun <T : Any> find(service: HostService<T>): T?
}
