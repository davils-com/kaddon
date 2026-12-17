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

package com.davils.kaddon.manifest.codec

import com.davils.kore.core.validation.report.ValidationReport

/**
 * Why a [ManifestCodec] refused an encoded manifest. A failure never shows the input beyond a short, escaped part.
 *
 * @since 1.0.0
 */
public sealed interface ManifestFailure {
    /**
     * The encoded manifest has more than [com.davils.kaddon.manifest.Limits.MAX_BYTES] bytes; nothing of it was read.
     *
     * @property size the number of bytes.
     * @since 1.0.0
     */
    public class TooLarge internal constructor(public val size: Int) : ManifestFailure {
        /**
         * Compares the size.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is TooLarge && other.size == size

        /**
         * Hashes the size.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = size

        /**
         * Shows the size.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "TooLarge(size=$size)"
    }

    /**
     * The structure of the encoded manifest was refused.
     *
     * @property reason why.
     * @property at where, as the path of the member, such as `dependencies[2].range`; a member name the schema does
     *   not know is shown escaped and shortened. Empty for the whole document.
     * @since 1.0.0
     */
    public class Malformed internal constructor(public val reason: MalformedReason, public val at: String) :
        ManifestFailure {
        /**
         * Compares the reason and the place.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Malformed && other.reason == reason && other.at == at

        /**
         * Hashes the reason and the place.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = listOf(reason, at).hashCode()

        /**
         * Shows the reason and the place.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "Malformed(reason=$reason, at=$at)"
    }

    /**
     * The manifest follows a schema other than [com.davils.kaddon.manifest.Manifests.SCHEMA]; nothing else of it was
     * read.
     *
     * @property schema the schema it names.
     * @since 1.0.0
     */
    public class UnsupportedSchema internal constructor(public val schema: Long) : ManifestFailure {
        /**
         * Compares the schema.
         *
         * @param other the object to compare with.
         * @return whether [other] is the same failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is UnsupportedSchema && other.schema == schema

        /**
         * Hashes the schema.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = schema.hashCode()

        /**
         * Shows the schema.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String = "UnsupportedSchema(schema=$schema)"
    }

    /**
     * The manifest is well formed, but its content is invalid.
     *
     * @property report every problem, with a code of [com.davils.kaddon.manifest.ViolationCodes] and the path of the
     *   member; its messages are fixed sentences that never quote the input.
     * @since 1.0.0
     */
    public class Invalid internal constructor(public val report: ValidationReport) : ManifestFailure {
        /**
         * Compares the violations of the reports.
         *
         * @param other the object to compare with.
         * @return whether [other] reports the same violations.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Invalid && other.report.violations == report.violations

        /**
         * Hashes the violations of the report.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = report.violations.hashCode()

        /**
         * Shows the codes of the violations.
         *
         * @return the failure as text.
         * @since 1.0.0
         */
        override fun toString(): String {
            val codes = report.violations.joinToString { violation -> violation.code.value }
            return "Invalid($codes)"
        }
    }
}
