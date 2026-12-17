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

package com.davils.kaddon.remote.fixture

import kotlinx.io.bytestring.ByteString

private const val RADIX: Int = 16

internal fun hex(text: String): ByteString {
    val digits = text.filterNot(Char::isWhitespace)
    val bytes = digits.chunked(2).map { pair -> pair.toInt(RADIX).toByte() }
    return ByteString(bytes.toByteArray())
}

internal fun bytesOf(vararg values: Int): ByteString = ByteString(
    ByteArray(values.size) { index -> values[index].toByte() },
)

internal fun filled(size: Int, value: Int = 1): ByteString = ByteString(ByteArray(size) { value.toByte() })
