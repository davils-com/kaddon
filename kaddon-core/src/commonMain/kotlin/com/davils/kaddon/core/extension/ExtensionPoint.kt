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
import com.davils.kaddon.core.internal.DOTTED_NAME
import com.davils.kaddon.core.internal.DOTTED_NAME_MESSAGE
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.reflect.KClass

/**
 * A point one addon declares with [com.davils.kaddon.core.addon.AddonSetup.declare] and other addons extend with
 * values of [T] through [com.davils.kaddon.core.addon.AddonSetup.extend]. Made with [extensionPoint] and usually held
 * in a top-level value that both sides share.
 *
 * A point is known by its [name]; an extension of a point with the same name but another [type] is refused. Immutable
 * and thread-safe.
 *
 * @param T the values of the extensions.
 * @property name the name of the point, lower-case labels separated by dots.
 * @property type the class of the values, against which every extension is checked.
 * @property cardinality how many extensions the point takes.
 * @since 1.0.0
 */
public class ExtensionPoint<T : Any> internal constructor(
    public val name: String,
    public val type: KClass<T>,
    public val cardinality: Cardinality,
    private val key: (T) -> String?,
) : Validatable {
    internal fun keyOf(value: T): String? = key(value)

    override fun ValidationScope.validate() {
        if (DOTTED_NAME.matches(name)) return
        fail(::name, DOTTED_NAME_MESSAGE, ViolationCodes.INVALID_NAME)
    }

    /**
     * Shows the name of the point.
     *
     * @return the point as text.
     * @since 1.0.0
     */
    override fun toString(): String = "ExtensionPoint($name)"
}
