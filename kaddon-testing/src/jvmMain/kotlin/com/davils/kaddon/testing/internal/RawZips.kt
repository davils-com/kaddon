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
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val LOCAL_SIGNATURE: Int = 0x04034b50
private const val CENTRAL_SIGNATURE: Int = 0x02014b50
private const val END_SIGNATURE: Int = 0x06054b50
private const val LOCAL_SIZE: Int = 30
private const val CENTRAL_SIZE: Int = 46
private const val END_SIZE: Int = 22
private const val VERSION: Short = 20
private const val DEFLATED: Short = 8
private const val DOS_TIME: Short = 0
private const val DOS_DATE: Short = 0x5C21
private const val NONE: Short = 0

internal fun rawZipOf(entries: List<Pair<String, ByteArray>>, encrypted: String? = null): ByteArray {
    val output = ByteArrayOutputStream()
    val central = ByteArrayOutputStream()
    entries.forEach { (name, content) ->
        val offset = output.size()
        val record = ZipRecord(name = name.encodeToByteArray(), content = content, isEncrypted = name == encrypted)
        output.write(localOf(record))
        output.write(record.compressed)
        central.write(centralOf(record, offset))
    }
    val start = output.size()
    output.write(central.toByteArray())
    output.write(endOf(count = entries.size, size = central.size(), start = start))
    return output.toByteArray()
}

private fun localOf(record: ZipRecord): ByteArray {
    val buffer = bufferOf(LOCAL_SIZE + record.name.size)
    buffer.putInt(LOCAL_SIGNATURE)
    buffer.putShort(VERSION)
    buffer.putShort(record.flags)
    buffer.describe(record)
    buffer.putShort(NONE)
    buffer.put(record.name)
    return buffer.array()
}

private fun centralOf(record: ZipRecord, offset: Int): ByteArray {
    val buffer = bufferOf(CENTRAL_SIZE + record.name.size)
    buffer.putInt(CENTRAL_SIGNATURE)
    buffer.putShort(VERSION)
    buffer.putShort(VERSION)
    buffer.putShort(record.flags)
    buffer.describe(record)
    repeat(times = 4) { buffer.putShort(NONE) }
    buffer.putInt(0)
    buffer.putInt(offset)
    buffer.put(record.name)
    return buffer.array()
}

private fun endOf(count: Int, size: Int, start: Int): ByteArray {
    val buffer = bufferOf(END_SIZE)
    buffer.putInt(END_SIGNATURE)
    buffer.putShort(NONE)
    buffer.putShort(NONE)
    buffer.putShort(count.toShort())
    buffer.putShort(count.toShort())
    buffer.putInt(size)
    buffer.putInt(start)
    buffer.putShort(NONE)
    return buffer.array()
}

private fun ByteBuffer.describe(record: ZipRecord) {
    putShort(DEFLATED)
    putShort(DOS_TIME)
    putShort(DOS_DATE)
    putInt(record.crc)
    putInt(record.compressed.size)
    putInt(record.content.size)
    putShort(record.name.size.toShort())
}

private fun bufferOf(size: Int): ByteBuffer {
    val buffer = ByteBuffer.allocate(size)
    return buffer.order(ByteOrder.LITTLE_ENDIAN)
}
