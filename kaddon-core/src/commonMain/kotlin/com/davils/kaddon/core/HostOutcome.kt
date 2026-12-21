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

/**
 * How [Host.start] ended when the host did not fail: it either runs, or an addon concluded its start.
 *
 * @since 1.1.0
 */
public sealed interface HostOutcome {
    /**
     * Every installed addon started, the work after the start ran and the host is [HostState.Running].
     *
     * @since 1.1.0
     */
    public object Running : HostOutcome {
        /**
         * Shows the outcome.
         *
         * @return `Running`.
         * @since 1.1.0
         */
        override fun toString(): String = "Running"
    }

    /**
     * An addon concluded the start of the host through [com.davils.kaddon.core.addon.AddonContext.conclude], such as
     * a second instance of an application that handed its arguments to the running one. No later addon started, the
     * work after the start ran for no addon, every addon that had started, [addon] included, was stopped again in the
     * reverse order and the host is [HostState.Stopped]. It is not a failure: nothing was reported to the failure
     * handler and the host published [HostEvent.Concluded] instead of [HostEvent.StartFailed].
     *
     * @property addon the addon that concluded the start.
     * @property reason the code the addon gave, such as `instance.handoff`: lower-case labels separated by dots of at
     * most [Limits.MAX_NAME_LENGTH] characters, never a value.
     * @since 1.1.0
     */
    public class Concluded(public val addon: AddonId, public val reason: String) : HostOutcome {
        /**
         * Compares the addon and the reason.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same outcome.
         * @since 1.1.0
         */
        override fun equals(other: Any?): Boolean = other is Concluded && other.addon == addon && other.reason == reason

        /**
         * Hashes the addon and the reason.
         *
         * @return the hash code.
         * @since 1.1.0
         */
        override fun hashCode(): Int = listOf(addon, reason).hashCode()

        /**
         * Shows the addon and the reason.
         *
         * @return the outcome as text.
         * @since 1.1.0
         */
        override fun toString(): String = "Concluded(addon=$addon, reason=$reason)"
    }
}
