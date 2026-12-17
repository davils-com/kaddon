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

import kotlin.reflect.KClass

/**
 * The addons of a host as each of them sees the others through [AddonContext.addons], and as the host shows them
 * through [com.davils.kaddon.core.Host.addons].
 *
 * During its start an addon sees the instances of the addons that started before it; from
 * [AddonSetup.started] on, and while the host runs, it sees all of them. A lookup creates no order between addons;
 * an addon that must start after another one declares it with [AddonSetup.requires]. The lookup only reads: no addon
 * can replace or remove another one through it. Every instance is checked against the class its addon recorded, or
 * the class the caller names, before it is handed out.
 *
 * Thread-safe; every call reads a consistent snapshot of the host.
 *
 * @since 1.0.0
 */
public interface AddonLookup {
    /**
     * The ids of the addons of the host, in the order they start.
     *
     * @since 1.0.0
     */
    public val installed: List<AddonId>

    /**
     * The ids of the addons that are [AddonState.Running], in the order they started.
     *
     * @since 1.0.0
     */
    public val running: List<AddonId>

    /**
     * Tells whether [addon] is [AddonState.Running] in the host.
     *
     * @param addon the addon.
     * @return `true` if it runs.
     * @since 1.0.0
     */
    public fun isRunning(addon: Addon<*, *, *>): Boolean

    /**
     * Returns the instance of [addon].
     *
     * @param I the instance of the addon.
     * @param addon the addon.
     * @return its instance, or null when it is not in the host, has not started yet, stops or stopped, or its
     *   instance is not of the class [addon] recorded.
     * @since 1.0.0
     */
    public fun <I : Any> find(addon: Addon<*, *, I>): I?

    /**
     * Returns the instance of the addon [id] if it is of [type], for an addon whose value is not shared, such as one
     * loaded from an archive.
     *
     * @param T the type the caller expects.
     * @param id the id of the addon.
     * @param type the class the instance must be of.
     * @return its instance, or null when it is not in the host, has not started yet, stops or stopped, or is not of
     *   [type].
     * @since 1.0.0
     */
    public fun <T : Any> find(id: AddonId, type: KClass<T>): T?
}
