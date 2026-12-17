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

import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.naming.NameRule
import com.davils.kore.core.naming.nameRule
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.version.SemanticVersion

/**
 * The identity of a host: its name, its version and the identifier of this instance.
 *
 * Immutable and thread-safe.
 *
 * @property name the name, a lower-case label such as `atlas` or `control-room`.
 * @property instance the identifier of this instance of the host.
 * @since 1.0.0
 */
public class HostIdentity internal constructor(
    public val name: String,
    private val declaredVersion: SemanticVersion?,
    public val instance: UuidV7,
) : Validatable {
    /**
     * The version of the host.
     *
     * @since 1.0.0
     */
    public val version: SemanticVersion = declaredVersion ?: PLACEHOLDER_VERSION

    override fun ValidationScope.validate() {
        if (!NAME_RULE.matches(name)) fail(::name, NAME_MESSAGE, ViolationCodes.INVALID_NAME)
        if (declaredVersion != null) return
        fail(::version, VERSION_MESSAGE, ViolationCodes.MISSING_VERSION)
    }

    /**
     * Compares the name, the version and the instance.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same identity.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is HostIdentity && name == other.name && version == other.version && instance == other.instance

    /**
     * Hashes the name, the version and the instance.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(name, version, instance).hashCode()

    /**
     * Shows the name and the instance, such as `atlas@019ad1e0-...`.
     *
     * @return the identity as text.
     * @since 1.0.0
     */
    override fun toString(): String = "$name@$instance"

    private companion object {
        private const val NAME_MESSAGE: String = "must be a lower-case label of at most " +
            "${Limits.MAX_NAME_LENGTH} characters of letters, digits and single dashes, such as atlas"

        private const val VERSION_MESSAGE: String = "is required"

        private val PLACEHOLDER_VERSION: SemanticVersion = SemanticVersion(major = 0, minor = 0, patch = 0)

        private val NAME_RULE: NameRule = nameRule {
            isStrict = true
            maxLength = Limits.MAX_NAME_LENGTH
            example = "atlas"
        }
    }
}
