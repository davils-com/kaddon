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

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import kotlin.reflect.KClass

/**
 * Describes an [ExtensionPoint], as [extensionPoint] hands it out.
 *
 * Not thread-safe: a builder is used only while its block runs.
 *
 * @param T the values of the extensions.
 * @since 1.0.0
 */
@DavilsDsl
public class ExtensionPointBuilder<T : Any> @PublishedApi internal constructor(
    private val name: String,
    private val type: KClass<T>,
) : ValidatingBuilder<ExtensionPoint<T>>() {
    private var key: (T) -> String? = { _ -> null }

    override val subject: String get() = "extension point"

    /**
     * How many extensions the point takes; [Cardinality.Multiple] by default.
     *
     * @since 1.0.0
     */
    public var cardinality: Cardinality = Cardinality.Multiple
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Gives every extension a key, which must be unique among the extensions of the point; without it the extensions
     * have no key. [block] is code of the application and runs during the setup of the extending addon; a key longer
     * than [com.davils.kaddon.core.Limits.MAX_KEY_LENGTH] fails that setup.
     *
     * @param block derives the key from the value of an extension.
     * @since 1.0.0
     */
    public fun key(block: (T) -> String) {
        checkOpen()
        key = block
    }

    override fun assemble(): ExtensionPoint<T> =
        ExtensionPoint(name = name, type = type, cardinality = cardinality, key = key)
}
