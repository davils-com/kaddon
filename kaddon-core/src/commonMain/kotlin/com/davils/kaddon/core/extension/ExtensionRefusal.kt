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

package com.davils.kaddon.core.extension

import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.internal.nameOf
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.validation.violation.ViolationCode

/**
 * Why the declaration of a point or an extension was refused. A refusal fails the installation or the load of the
 * addon it is reported for, under the violation [code], and shows the name of the point and an escaped key, never a
 * value.
 *
 * @property point the name of the point.
 * @property code the violation code the refusal is reported with.
 * @since 1.0.0
 */
public sealed class ExtensionRefusal(public val point: String, public val code: ViolationCode) {
    internal abstract val message: String

    internal open val detail: String? get() = null

    /**
     * No addon of the host declares the point; only a host that is built refuses it, a loaded addon waits for the
     * point.
     *
     * @param point the name of the point.
     * @since 1.0.0
     */
    public class UnknownPoint(point: String) : ExtensionRefusal(point, ViolationCodes.UNKNOWN_POINT) {
        override val message: String get() = "extends the point $point, which no addon of the host declares"
    }

    /**
     * Another addon declares a point of the same name.
     *
     * @param point the name of the point.
     * @since 1.0.0
     */
    public class DuplicatePoint(point: String) : ExtensionRefusal(point, ViolationCodes.DUPLICATE_POINT) {
        override val message: String get() = "declares the point $point, which another addon declares"
    }

    /**
     * The extension or the point has a value of another class than its counterpart.
     *
     * @param point the name of the point.
     * @since 1.0.0
     */
    public class WrongType(point: String) : ExtensionRefusal(point, ViolationCodes.WRONG_EXTENSION_TYPE) {
        override val message: String get() = "extends the point $point with a value of another class than it takes"
    }

    /**
     * The point takes a single extension and has one.
     *
     * @param point the name of the point.
     * @since 1.0.0
     */
    public class SingleTaken(point: String) : ExtensionRefusal(point, ViolationCodes.SINGLE_TAKEN) {
        override val message: String get() = "extends the point $point, which takes a single extension"
    }

    /**
     * Another extension of the point has the same key.
     *
     * @param point the name of the point.
     * @property key the key.
     * @since 1.0.0
     */
    public class DuplicateKey(point: String, public val key: String) :
        ExtensionRefusal(point, ViolationCodes.DUPLICATE_KEY) {
        @OptIn(DavilsInternal::class)
        private val shown: String get() = SafeText.quoted(key)

        override val detail: String get() = "key=$shown"

        override val message: String get() = "extends the point $point with the key $shown, which another has"
    }

    /**
     * The point would hold more extensions than the limit of the host.
     *
     * @param point the name of the point.
     * @property limit the limit of extensions of one point.
     * @since 1.0.0
     */
    public class LimitReached(point: String, public val limit: Int) :
        ExtensionRefusal(point, ViolationCodes.TOO_MANY_EXTENSIONS) {
        override val detail: String get() = "limit=$limit"

        override val message: String get() = "extends the point $point beyond its limit of $limit extensions"
    }

    /**
     * Compares the kind, the point and the key or the limit.
     *
     * @param other the object to compare with.
     * @return whether [other] is the same refusal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is ExtensionRefusal && other::class == this::class && other.point == point && other.detail == detail

    /**
     * Hashes the kind, the point and the key or the limit.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(nameOf(this::class), point, detail).hashCode()

    /**
     * Shows the kind, the point and the escaped key or the limit.
     *
     * @return the refusal as text.
     * @since 1.0.0
     */
    override fun toString(): String {
        val shown = detail?.let { found -> ", $found" }.orEmpty()
        return "${nameOf(this::class)}(point=$point$shown)"
    }
}
