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

package com.davils.kaddon.remote.internal

internal fun isWellFormed(text: String): Boolean {
    var index = 0
    var isValid = true
    while (isValid && index < text.length) {
        val char = text[index]
        val isPair = char.isHighSurrogate() && text.getOrNull(index + 1)?.isLowSurrogate() == true
        isValid = isPair || !char.isSurrogate()
        index += 1 + isPair.compareTo(false)
    }
    return isValid
}

internal fun isText(text: String, maxLength: Int): Boolean = text.length <= maxLength && isWellFormed(text)

internal fun isName(text: String, maxLength: Int): Boolean = text.isNotEmpty() && isText(text, maxLength)

internal fun isTextMap(values: Map<String, String>, maxKeyLength: Int, maxValueLength: Int): Boolean =
    values.all { (key, value) -> isName(key, maxKeyLength) && isText(value, maxValueLength) }
