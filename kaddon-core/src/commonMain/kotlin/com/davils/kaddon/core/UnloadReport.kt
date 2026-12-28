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
 * @param undrained the addons whose drain of a point failed or did not end in time.
 * @since 1.0.0
 */
public class UnloadReport internal constructor(
    addons: List<AddonId>,
    unclean: List<AddonId>,
    public val retained: Int,
    undrained: List<AddonId>,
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
     * The addons that declare a point the unloaded extensions left and whose drain, declared with
     * [com.davils.kaddon.core.addon.AddonSetup.declare], failed or did not end in time, in the order they were asked.
     * The extensions left anyway, so work that still used them may have been cut off. Such an addon was not
     * necessarily unloaded itself.
     *
     * @since 1.2.0
     */
    public val undrained: List<AddonId> = undrained.immutableList()

    /**
     * Whether every addon stopped cleanly, no coroutine was retained and every point the extensions left was drained.
     *
     * @since 1.0.0
     */
    public val isClean: Boolean get() = unclean.isEmpty() && undrained.isEmpty() && retained == 0

    private val parts: List<Any> get() = listOf(addons, unclean, retained, undrained)

    /**
     * Compares the addons, the unclean addons, the retained coroutines and the undrained addons.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same report.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is UnloadReport && other.parts == parts

    /**
     * Hashes the addons, the unclean addons, the retained coroutines and the undrained addons.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = parts.hashCode()

    /**
     * Shows the addons, the unclean addons, the retained coroutines and the undrained addons.
     *
     * @return the report as text.
     * @since 1.0.0
     */
    override fun toString(): String =
        "UnloadReport(addons=$addons, unclean=$unclean, retained=$retained, undrained=$undrained)"
}
