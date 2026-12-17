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
import com.davils.kaddon.core.internal.nameOf
import kotlin.reflect.KClass
import kotlin.time.Duration

/**
 * Why [Host.start] did not start the host.
 *
 * @since 1.0.0
 */
public sealed interface StartFailure {
    /**
     * The host was started before.
     *
     * @since 1.0.0
     */
    public object AlreadyStarted : StartFailure {
        /**
         * Shows the failure.
         *
         * @return `AlreadyStarted`.
         * @since 1.0.0
         */
        override fun toString(): String = "AlreadyStarted"
    }

    /**
     * The shutdown of the host had begun.
     *
     * @since 1.0.0
     */
    public object ShuttingDown : StartFailure {
        /**
         * Shows the failure.
         *
         * @return `ShuttingDown`.
         * @since 1.0.0
         */
        override fun toString(): String = "ShuttingDown"
    }

    /**
     * An addon failed in its start or in the work it declared for after the start.
     *
     * @property addon the addon.
     * @property cause the class of what it threw; its message is never kept.
     * @since 1.0.0
     */
    public class AddonFailed(public val addon: AddonId, public val cause: KClass<out Throwable>) : StartFailure {
        /**
         * Compares the addon and the cause.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is AddonFailed && other.addon == addon && other.cause == cause

        /**
         * Hashes the addon and the cause.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, cause).hashCode()

        /**
         * Shows the addon and the class of the cause.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "AddonFailed(addon=$addon, cause=${nameOf(cause)})"
    }

    /**
     * An addon did not finish a phase of its start within its timeout.
     *
     * @property addon the addon.
     * @property phase the phase.
     * @property timeout the timeout of the phase.
     * @since 1.0.0
     */
    public class TimedOut(
        public val addon: AddonId,
        public val phase: StartPhase,
        public val timeout: Duration,
    ) : StartFailure {
        /**
         * Compares the addon, the phase and the timeout.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is TimedOut && other.addon == addon && other.phase == phase && other.timeout == timeout

        /**
         * Hashes the addon, the phase and the timeout.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(addon, phase, timeout).hashCode()

        /**
         * Shows the addon, the phase and the timeout.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "TimedOut(addon=$addon, phase=$phase, timeout=$timeout)"
    }

    /**
     * The shutdown refused the tasks of an addon, because it had begun or a task name was taken.
     *
     * @property addon the addon.
     * @since 1.0.0
     */
    public class ShutdownRefused(public val addon: AddonId) : StartFailure {
        /**
         * Compares the addon.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is ShutdownRefused && other.addon == addon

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
        override fun toString(): String = "ShutdownRefused(addon=$addon)"
    }
}
