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

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.MalformedReason
import com.davils.kaddon.remote.channel.ChannelName
import com.davils.kaddon.remote.message.MessageType
import com.davils.krypt.cose.cbor.CborBytes
import com.davils.krypt.cose.cbor.CborInteger
import com.davils.krypt.cose.cbor.CborItem
import com.davils.krypt.cose.cbor.CborMap
import com.davils.krypt.cose.cbor.CborText
import kotlinx.io.bytestring.ByteString

internal class Fields(private val type: MessageType, private val map: CborMap) {
    private val names: List<String> = fieldsOf(type)

    init {
        map.keys.forEach(::checkKey)
        names.indices.forEach { index -> itemAt(index) }
    }

    fun number(index: Int): Long {
        val item = itemAt(index) as? CborInteger ?: refuse(MalformedReason.WrongType, index)
        if (item.isNegative) refuse(MalformedReason.WrongType, index)
        return item.toLongOrNull() ?: refuse(MalformedReason.OverLimit, index)
    }

    fun number(index: Int, range: IntRange): Int {
        val value = number(index)
        if (value > range.last) refuse(MalformedReason.OverLimit, index)
        if (value < range.first) refuse(MalformedReason.InvalidValue, index)
        return value.toInt()
    }

    fun id(index: Int): Long {
        val value = number(index)
        if (value == 0L) refuse(MalformedReason.InvalidValue, index)
        return value
    }

    fun <T> code(index: Int, ids: Map<T, Int>): T {
        val value = number(index)
        val found = ids.entries.firstOrNull { entry -> entry.value.toLong() == value }
            ?: refuse(MalformedReason.InvalidValue, index)
        return found.key
    }

    fun bytes(index: Int, sizes: IntRange): ByteString {
        val item = itemAt(index) as? CborBytes ?: refuse(MalformedReason.WrongType, index)
        if (item.bytes.size > sizes.last) refuse(MalformedReason.OverLimit, index)
        if (item.bytes.size < sizes.first) refuse(MalformedReason.InvalidValue, index)
        return item.bytes
    }

    fun text(index: Int, maxLength: Int): String = textOf(itemAt(index), maxLength, index)

    fun name(index: Int, maxLength: Int): String {
        val text = text(index, maxLength)
        if (text.isEmpty()) refuse(MalformedReason.InvalidValue, index)
        return text
    }

    fun channel(index: Int): ChannelName {
        val text = text(index, Limits.MAX_CHANNEL_LENGTH)
        return ChannelName.parseOrNull(text) ?: refuse(MalformedReason.InvalidValue, index)
    }

    fun textMap(index: Int, bounds: MapBounds): Map<String, String> {
        val item = itemAt(index) as? CborMap ?: refuse(MalformedReason.WrongType, index)
        if (item.size > bounds.entries) refuse(MalformedReason.OverLimit, index)
        val entries = item.entries.map { (key, value) ->
            val name = textOf(key, bounds.keyLength, index)
            if (name.isEmpty()) refuse(MalformedReason.InvalidValue, index)
            name to textOf(value, bounds.valueLength, index)
        }
        return entries.toMap()
    }

    private fun textOf(item: CborItem, maxLength: Int, index: Int): String {
        val text = item as? CborText ?: refuse(MalformedReason.WrongType, index)
        if (text.text.length > maxLength) refuse(MalformedReason.OverLimit, index)
        return text.text
    }

    private fun itemAt(index: Int): CborItem = map[index + 1L] ?: refuse(MalformedReason.MissingKey, index)

    private fun checkKey(key: CborItem) {
        val number = (key as? CborInteger)?.toLongOrNull() ?: throw Refusal(MalformedReason.UnknownKey, type.name)
        val isKnown = number == TYPE_KEY || number in 1L..names.size
        if (!isKnown) throw Refusal(MalformedReason.UnknownKey, "${type.name}.$number")
    }

    private fun refuse(reason: MalformedReason, index: Int): Nothing =
        throw Refusal(reason, "${type.name}.${names[index]}")
}
