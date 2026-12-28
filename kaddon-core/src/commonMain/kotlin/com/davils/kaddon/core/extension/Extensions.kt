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

package com.davils.kaddon.core.extension

import kotlinx.coroutines.flow.StateFlow

/**
 * The extensions of a point, as the addon that declared it sees them through
 * [com.davils.kaddon.core.addon.AddonSetup.declare].
 *
 * The view is filled once the host was built and changes while addons are loaded and unloaded: an extension of an
 * addon that is loaded appears, one of an addon that is unloaded disappears. The extensions come in the order of
 * their [Extension.order], then in the order the addons start, then in the order an addon contributed them.
 *
 * An extension is visible before the start of its addon and disappears after its stop. An addon that must let go of
 * the extensions while their addon still runs declares its point with a drain.
 *
 * Thread-safe.
 *
 * @param T the values of the extensions.
 * @property point the name of the point.
 * @property values the extensions now.
 * @since 1.0.0
 */
public class Extensions<T : Any> internal constructor(
    public val point: String,
    public val values: StateFlow<List<Extension<T>>>,
) {
    /**
     * Shows the name of the point and the number of its extensions.
     *
     * @return the view as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Extensions($point, ${values.value.size})"
}
