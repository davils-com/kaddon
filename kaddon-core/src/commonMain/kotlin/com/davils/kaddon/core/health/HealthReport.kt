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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.core.health

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

/**
 * The health of a host and of each of its addons, as [com.davils.kaddon.core.Host.health] reports it.
 *
 * [status] is the worst status of the addons, where an addon that failed while it ran counts as
 * [HealthStatus.Degraded]; it is [HealthStatus.Down] whenever the host does not run.
 *
 * Immutable and thread-safe.
 *
 * @property status the health of the host.
 * @since 1.0.0
 */
public class HealthReport internal constructor(public val status: HealthStatus, addons: List<AddonHealth>) {
    /**
     * The health of every addon, in the order the addons start.
     *
     * @since 1.0.0
     */
    public val addons: List<AddonHealth> = addons.immutableList()

    /**
     * Compares the status and the health of every addon.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same report.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is HealthReport && other.status == status && other.addons == addons

    /**
     * Hashes the status and the health of every addon.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(status, addons).hashCode()

    /**
     * Shows the status and the health of every addon.
     *
     * @return the report as text.
     * @since 1.0.0
     */
    override fun toString(): String = "HealthReport($status, addons=$addons)"
}
