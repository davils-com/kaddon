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

package com.davils.kaddon.archive.internal

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

private const val LOCAL_SIGNATURE: Int = 0x04034b50
private const val LOCAL_HEADER_SIZE: Int = 30
private const val FLAGS_OFFSET: Int = 6
private const val ENCRYPTED_FLAG: Int = 0x01
private const val BYTE_MASK: Int = 0xFF
private const val BYTE_BITS: Int = 8
private const val INT_BYTES: Int = 4

internal class ZipReading(private val bytes: ByteArray) : ZipInputStream(ByteArrayInputStream(bytes)) {
    val isNextEncrypted: Boolean
        get() {
            val offset = bytes.size - `in`.available()
            val hasHeader = offset + LOCAL_HEADER_SIZE <= bytes.size && intAt(offset) == LOCAL_SIGNATURE
            return hasHeader && bytes[offset + FLAGS_OFFSET].toInt() and ENCRYPTED_FLAG != 0
        }

    private fun intAt(offset: Int): Int = (0 until INT_BYTES).fold(0) { value, index ->
        val byte = bytes[offset + index].toInt() and BYTE_MASK
        value or (byte shl BYTE_BITS * index)
    }
}
