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

/**
 * Creates an extension point for values of [T].
 * ```
 * val Routes = extensionPoint<Route>(name = "billing.routes") {
 *     key { route -> route.path }
 * }
 * ```
 *
 * @param T the values of the extensions; its class is recorded and every extension is checked against it.
 * @param name the name of the point: lower-case labels of letters, digits and single dashes, separated by dots, of at
 *   most [com.davils.kaddon.core.Limits.MAX_NAME_LENGTH] characters.
 * @param block describes the point.
 * @return the point.
 * @throws com.davils.kore.core.validation.report.ValidationException when the name is not valid.
 * @since 1.0.0
 */
public inline fun <reified T : Any> extensionPoint(
    name: String,
    block: ExtensionPointBuilder<T>.() -> Unit = {},
): ExtensionPoint<T> {
    val builder = ExtensionPointBuilder(name = name, type = T::class)
    builder.block()
    return builder.build()
}
