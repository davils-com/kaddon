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

package com.davils.kaddon.loader.visibility

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

/**
 * What the class spaces of a loader see besides their own classes and the exports of their dependencies, as
 * [VisibilityBuilder] describes it.
 *
 * Immutable and thread-safe.
 *
 * @property hostLoader the class loader of the host, which serves the [shared] packages and nothing else.
 * @property shared the packages taken from [hostLoader].
 * @property platform what is taken from the JDK.
 * @since 1.0.0
 */
public class Visibility internal constructor(
    public val hostLoader: ClassLoader,
    public val shared: SharedPackages,
    public val platform: PlatformAccess,
) : Validatable {
    override fun ValidationScope.validate(): Unit = Unit

    /**
     * Compares the host loader, the shared packages and the platform access.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same visibility.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is Visibility && other.hostLoader === hostLoader && other.shared == shared && other.platform == platform

    /**
     * Hashes the host loader, the shared packages and the platform access.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(System.identityHashCode(hostLoader), shared, platform).hashCode()

    /**
     * Shows the shared packages and the platform access.
     *
     * @return the visibility as text.
     * @since 1.0.0
     */
    override fun toString(): String = "Visibility(shared=$shared, platform=$platform)"
}
