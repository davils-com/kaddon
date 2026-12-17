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

import kotlinx.coroutines.flow.StateFlow

/**
 * The handle of an addon in a host: its id, its origin and its state, as [com.davils.kaddon.core.Host.handles] and
 * [com.davils.kaddon.core.Host.load] hand it out. A handle stays valid after the addon was unloaded; its state then
 * is [AddonState.Unloaded] for good.
 *
 * Thread-safe.
 *
 * @property id the id of the addon.
 * @property origin where the addon comes from.
 * @property state the state of the addon.
 * @since 1.0.0
 */
public class AddonHandle internal constructor(
    public val id: AddonId,
    public val origin: AddonOrigin,
    public val state: StateFlow<AddonState>,
) {
    /**
     * Shows the id and the state of the addon.
     *
     * @return the handle as text.
     * @since 1.0.0
     */
    override fun toString(): String = "AddonHandle($id, ${state.value})"
}
