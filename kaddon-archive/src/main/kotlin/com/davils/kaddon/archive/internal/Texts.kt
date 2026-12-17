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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.archive.internal

import com.davils.kaddon.archive.Limits
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlin.reflect.KClass

private const val UNNAMED_TYPE: String = "Throwable"

internal fun shown(name: String): String = SafeText.quoted(name, Limits.MAX_SHOWN_NAME_LENGTH)

internal fun isShownAsIs(text: String): Boolean {
    val points = text.codePoints()
    return points.allMatch(SafeText::isSafe)
}

internal fun shownReason(reason: String): String = SafeText.quoted(reason, Limits.MAX_REASON_LENGTH)

internal fun nameOf(type: KClass<*>): String = type.simpleName ?: UNNAMED_TYPE
