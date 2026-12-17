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

package com.davils.kaddon.core

import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.validation.report.ValidationReport

/**
 * Why [Host.load] or [Host.reload] did not load an addon. The origin handed to the call is released whatever the
 * failure.
 *
 * @since 1.0.0
 */
public sealed interface LoadFailure {
    /**
     * The host does not run: it was not started, failed to start or is shutting down.
     *
     * @since 1.0.0
     */
    public object NotRunning : LoadFailure {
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
    public object Reentrant : LoadFailure {
        /**
         * Shows the failure.
         *
         * @return `Reentrant`.
         * @since 1.0.0
         */
        override fun toString(): String = "Reentrant"
    }

    /**
     * An addon with the same id is loaded.
     *
     * @property addon the id.
     * @since 1.0.0
     */
    public class Duplicate(public val addon: AddonId) : LoadFailure {
        /**
         * Compares the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Duplicate && other.addon == addon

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
        override fun toString(): String = "Duplicate(addon=$addon)"
    }

    /**
     * The configuration or the declarations of the addon are not valid.
     *
     * @property addon the addon.
     * @property report what is not valid; it names ids, names and violation codes, never a value.
     * @since 1.0.0
     */
    public class Invalid(public val addon: AddonId, public val report: ValidationReport) : LoadFailure {
        /**
         * Compares the addon and the report.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Invalid && other.addon == addon && other.report == report

        /**
         * Hashes the addon and the report.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, report).hashCode()

        /**
         * Shows the addon and the report.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Invalid(addon=$addon, errors=${report.errors.size})"
    }

    /**
     * The addon requires an addon that does not run.
     *
     * @property addon the addon.
     * @property dependency the addon it requires.
     * @since 1.0.0
     */
    public class MissingDependency(public val addon: AddonId, public val dependency: AddonId) : LoadFailure {
        /**
         * Compares the addon and the dependency.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is MissingDependency && other.addon == addon && other.dependency == dependency

        /**
         * Hashes the addon and the dependency.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, dependency).hashCode()

        /**
         * Shows the addon and the dependency.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "MissingDependency(addon=$addon, dependency=$dependency)"
    }

    /**
     * The host holds as many addons as its limits allow.
     *
     * @property limit the limit of addons of the host.
     * @since 1.0.0
     */
    public class LimitReached(public val limit: Int) : LoadFailure {
        /**
         * Compares the limit.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is LimitReached && other.limit == limit

        /**
         * Hashes the limit.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = limit.hashCode()

        /**
         * Shows the limit.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "LimitReached(limit=$limit)"
    }

    /**
     * The configuration or the setup of the addon threw.
     *
     * @property addon the addon.
     * @since 1.0.0
     */
    public class SetupFailed(public val addon: AddonId) : LoadFailure {
        /**
         * Compares the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is SetupFailed && other.addon == addon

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
        override fun toString(): String = "SetupFailed(addon=$addon)"
    }

    /**
     * The addon did not start; it was stopped and withdrawn again.
     *
     * @property addon the addon.
     * @property failure why it did not start.
     * @since 1.0.0
     */
    public class StartFailed(public val addon: AddonId, public val failure: StartFailure) : LoadFailure {
        /**
         * Compares the addon and the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is StartFailed && other.addon == addon && other.failure == failure

        /**
         * Hashes the addon and the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, failure).hashCode()

        /**
         * Shows the addon and the failure.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "StartFailed(addon=$addon, failure=$failure)"
    }

    /**
     * The addon a reload replaces could not be unloaded; nothing changed.
     *
     * @property failure why it could not be unloaded.
     * @since 1.0.0
     */
    public class UnloadFailed(public val failure: UnloadFailure) : LoadFailure {
        /**
         * Compares the failure.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is UnloadFailed && other.failure == failure

        /**
         * Hashes the failure.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = failure.hashCode()

        /**
         * Shows the failure.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "UnloadFailed(failure=$failure)"
    }
}
