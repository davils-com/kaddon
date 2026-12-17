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

package com.davils.kaddon.process.server

import com.davils.kaddon.archive.ArchiveFailure
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.core.LoadFailure

/**
 * Why [ProcessIsolation.load] did not load an addon. Every failure leaves no process behind.
 *
 * @since 1.0.0
 */
public sealed interface ProcessLoadFailure {
    /**
     * The archive could not be read.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class Unreadable internal constructor(public val failure: ArchiveFailure) : ProcessLoadFailure {
        /**
         * Compares the failures.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Unreadable && other.failure == failure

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
        override fun toString(): String = "Unreadable(failure=$failure)"
    }

    /**
     * The verifier of the host refused the archive.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class Unverified internal constructor(public val failure: VerificationFailure) : ProcessLoadFailure {
        /**
         * Compares the failures.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Unverified && other.failure == failure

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
        override fun toString(): String = "Unverified(failure=$failure)"
    }

    /**
     * The settings break the limits of [com.davils.kaddon.remote.Limits]: too many, a key or a value too long, or text
     * with a lone surrogate.
     *
     * @since 1.0.0
     */
    public object InvalidSettings : ProcessLoadFailure {
        /**
         * Shows the failure.
         *
         * @return `InvalidSettings`.
         * @since 1.0.0
         */
        override fun toString(): String = "InvalidSettings"
    }

    /**
     * The same addon is being loaded by this process isolation already.
     *
     * @since 1.0.0
     */
    public object Busy : ProcessLoadFailure {
        /**
         * Shows the failure.
         *
         * @return `Busy`.
         * @since 1.0.0
         */
        override fun toString(): String = "Busy"
    }

    /**
     * The first process of the addon could not be started; nothing is restarted.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class NotStarted internal constructor(public val failure: ProcessFailure) : ProcessLoadFailure {
        /**
         * Compares the failures.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is NotStarted && other.failure == failure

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
        override fun toString(): String = "NotStarted(failure=$failure)"
    }

    /**
     * The host refused the proxy addon, such as because an addon with the same id is loaded; the process was ended.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class NotLoaded internal constructor(public val failure: LoadFailure) : ProcessLoadFailure {
        /**
         * Compares the failures.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is NotLoaded && other.failure == failure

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
        override fun toString(): String = "NotLoaded(failure=$failure)"
    }
}
