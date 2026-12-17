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

import com.davils.kaddon.remote.message.MessageType
import com.davils.krypt.cose.cbor.Cbor
import com.davils.krypt.cose.cbor.CborBytes
import com.davils.krypt.cose.cbor.CborInteger
import com.davils.krypt.cose.cbor.CborItem
import com.davils.krypt.cose.cbor.CborMap
import com.davils.krypt.cose.cbor.CborText
import kotlinx.io.bytestring.ByteString

internal fun number(value: Long): CborItem = CborInteger.of(value)

internal fun text(value: String): CborItem = CborText(value)

internal fun bytes(size: Int): CborItem = CborBytes(filled(size))

internal fun textMap(values: Map<String, String>): CborItem =
    CborMap(values.map { (key, value) -> CborText(key) to CborText(value) })

internal fun frameOf(type: MessageType, vararg fields: CborItem): ByteString {
    val typed = listOf(CborInteger.of(0L) to CborInteger.of(type.id.toLong()))
    val entries = fields.mapIndexed { index, item -> CborInteger.of(index + 1L) to item }
    return Cbor.encode(CborMap(typed + entries))
}
