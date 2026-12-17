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

package com.davils.kaddon.core

import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

/**
 * What [Host.unload] unloaded.
 *
 * Immutable and thread-safe.
 *
 * @param addons the addons that were unloaded.
 * @param unclean the addons whose stop failed or did not end in time.
 * @property retained how many coroutines of the unloaded addons still ran when the stop timeout ended after their
 *   scopes were cancelled; they hold on to what they reference until they end.
 * @since 1.0.0
 */
public class UnloadReport internal constructor(
    addons: List<AddonId>,
    unclean: List<AddonId>,
    public val retained: Int,
) {
    /**
     * The addons that were unloaded, in the order they were unloaded.
     *
     * @since 1.0.0
     */
    public val addons: List<AddonId> = addons.immutableList()

    /**
     * The addons whose stop failed or did not end in time, in the order they were unloaded.
     *
     * @since 1.0.0
     */
    public val unclean: List<AddonId> = unclean.immutableList()

    /**
     * Whether every addon stopped cleanly and no coroutine was retained.
     *
     * @since 1.0.0
     */
    public val isClean: Boolean get() = unclean.isEmpty() && retained == 0

    /**
     * Compares the addons, the unclean addons and the retained coroutines.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same report.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is UnloadReport && other.addons == addons && other.unclean == unclean && other.retained == retained

    /**
     * Hashes the addons, the unclean addons and the retained coroutines.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(addons, unclean, retained).hashCode()

    /**
     * Shows the addons, the unclean addons and the retained coroutines.
     *
     * @return the report as text.
     * @since 1.0.0
     */
    override fun toString(): String = "UnloadReport(addons=$addons, unclean=$unclean, retained=$retained)"
}
