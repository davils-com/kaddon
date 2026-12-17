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

package com.davils.kaddon.core.health

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonState

/**
 * The health of one addon in a [HealthReport].
 *
 * Immutable and thread-safe.
 *
 * @property addon the addon.
 * @property status its health: what its checks report while it runs, [HealthStatus.Down] when a check fails or does
 *   not end in time and whenever it does not run.
 * @property state its state when the report was made.
 * @since 1.0.0
 */
public class AddonHealth internal constructor(
    public val addon: AddonId,
    public val status: HealthStatus,
    public val state: AddonState,
) {
    /**
     * Compares the addon, the status and the state.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same health.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is AddonHealth && other.addon == addon && other.status == status && other.state == state

    /**
     * Hashes the addon, the status and the state.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(addon, status, state).hashCode()

    /**
     * Shows the addon, the status and the state.
     *
     * @return the health as text.
     * @since 1.0.0
     */
    override fun toString(): String = "AddonHealth($addon, $status, $state)"
}
