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

import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.Call
import com.davils.kaddon.remote.message.Fault
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.HealthReply
import com.davils.kaddon.remote.message.Hello
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.Notify
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.message.Reply
import com.davils.kaddon.remote.message.Settings
import com.davils.kaddon.remote.message.Start
import com.davils.kaddon.remote.message.Started
import com.davils.kaddon.remote.message.Stop
import com.davils.kaddon.remote.message.Stopped
import com.davils.krypt.cose.cbor.Cbor
import com.davils.krypt.cose.cbor.CborBytes
import com.davils.krypt.cose.cbor.CborInteger
import com.davils.krypt.cose.cbor.CborItem
import com.davils.krypt.cose.cbor.CborMap
import com.davils.krypt.cose.cbor.CborText
import kotlinx.io.bytestring.ByteString

internal fun writeMessage(message: Message): ByteString {
    val values = valuesOf(message)
    val typed = listOf(numberOf(TYPE_KEY) to numberOf(message.type.id.toLong()))
    val fields = values.mapIndexed { index, value -> numberOf(index + 1L) to value }
    return Cbor.encode(CborMap(typed + fields))
}

private fun valuesOf(message: Message): List<CborItem> = when (message) {
    is Hello -> listOf(numberOf(message.protocol), CborBytes(message.token))
    is Ready -> listOf(numberOf(message.protocol), CborText(message.version.toString()))
    is Load -> loadValuesOf(message)
    is Settings -> listOf(textMapOf(message.values))
    is Start, is Started, is Stop, is Stopped -> emptyList()
    is Health -> listOf(numberOf(message.id))
    is HealthReply -> listOf(numberOf(message.id), numberOf(HEALTH_IDS.getValue(message.status)))
    is Call -> listOf(numberOf(message.id), CborText(message.channel.value), CborBytes(message.payload))
    is Reply -> listOf(numberOf(message.id), CborBytes(message.payload))
    is Fault -> listOf(numberOf(message.id), numberOf(message.code.id))
    is Notify -> listOf(CborText(message.channel.value), CborBytes(message.payload))
    is Log -> logValuesOf(message)
    is Bye -> listOf(numberOf(message.reason.id))
}

private fun loadValuesOf(load: Load): List<CborItem> =
    listOf(numberOf(load.part), numberOf(load.total), CborBytes(load.digest), CborBytes(load.bytes))

private fun logValuesOf(log: Log): List<CborItem> =
    listOf(numberOf(LEVEL_IDS.getValue(log.level)), CborText(log.logger), CborText(log.message), textMapOf(log.fields))

private fun numberOf(value: Int): CborInteger = CborInteger.of(value.toLong())

private fun numberOf(value: Long): CborInteger = CborInteger.of(value)

private fun textMapOf(values: Map<String, String>): CborMap =
    CborMap(values.map { (key, value) -> CborText(key) to CborText(value) })
