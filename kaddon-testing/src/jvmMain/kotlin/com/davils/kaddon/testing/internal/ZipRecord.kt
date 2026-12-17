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

package com.davils.kaddon.testing.internal

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

private const val UTF8_FLAG: Int = 0x0800
private const val ENCRYPTED_FLAG: Int = 0x0001

internal class ZipRecord(val name: ByteArray, val content: ByteArray, val isEncrypted: Boolean) {
    val compressed: ByteArray = deflated(content)
    val crc: Int = crcOf(content)
    val flags: Short get() = (UTF8_FLAG or (ENCRYPTED_FLAG.takeIf { isEncrypted } ?: 0)).toShort()

    private companion object {
        private fun deflated(content: ByteArray): ByteArray {
            val bytes = ByteArrayOutputStream()
            Deflater(Deflater.BEST_COMPRESSION, true).use { deflater ->
                DeflaterOutputStream(bytes, deflater).use { output -> output.write(content) }
            }
            return bytes.toByteArray()
        }

        private fun crcOf(content: ByteArray): Int {
            val crc = CRC32()
            crc.update(content)
            return crc.value.toInt()
        }
    }
}
