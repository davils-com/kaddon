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
 * Why [Host.unload] did not unload an addon.
 *
 * @since 1.0.0
 */
public sealed interface UnloadFailure {
    /**
     * The host does not run: it was not started, failed to start or is shutting down.
     *
     * @since 1.0.0
     */
    public object NotRunning : UnloadFailure {
        /**
         * Shows the failure.
         *
         * @return `NotRunning`.
         * @since 1.0.0
         */
        override fun toString(): String = "NotRunning"
    }

    /**
     * The call came from within a start, a stop or another change of the host, which it would wait for forever.
     *
     * @since 1.0.0
     */
    public object Reentrant : UnloadFailure {
        /**
         * Shows the failure.
         *
         * @return `Reentrant`.
         * @since 1.0.0
         */
        override fun toString(): String = "Reentrant"
    }

    /**
     * No addon with the id is loaded.
     *
     * @property addon the id.
     * @since 1.0.0
     */
    public class NotLoaded(public val addon: AddonId) : UnloadFailure {
        /**
         * Compares the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is NotLoaded && other.addon == addon

        /**
         * Hashes the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = addon.hashCode()

        /**
         * Shows the addon.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "NotLoaded(addon=$addon)"
    }

    /**
     * Other addons require the addon and the policy was [UnloadPolicy.Refuse].
     *
     * @property addon the addon.
     * @param dependents every addon that requires it.
     * @since 1.0.0
     */
    public class HasDependents(public val addon: AddonId, dependents: List<AddonId>) : UnloadFailure {
        /**
         * Every addon that requires it, directly or not, in the order they started.
         *
         * @since 1.0.0
         */
        public val dependents: List<AddonId> = dependents.immutableList()

        /**
         * Compares the addon and the dependents.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is HasDependents && other.addon == addon && other.dependents == dependents

        /**
         * Hashes the addon and the dependents.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, dependents).hashCode()

        /**
         * Shows the addon and the dependents.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "HasDependents(addon=$addon, dependents=$dependents)"
    }

    /**
     * Pipeline executions still ran interceptors of the addons to unload when the drain timeout of the host ended;
     * nothing was unloaded and the addons run on. The addons that had already drained a point for this unload were
     * asked to resume.
     *
     * @property addon the addon.
     * @since 1.0.0
     */
    public class Busy(public val addon: AddonId) : UnloadFailure {
        /**
         * Compares the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Busy && other.addon == addon

        /**
         * Hashes the addon.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = addon.hashCode()

        /**
         * Shows the addon.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Busy(addon=$addon)"
    }
}
