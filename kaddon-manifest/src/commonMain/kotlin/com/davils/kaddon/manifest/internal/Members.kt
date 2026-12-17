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

package com.davils.kaddon.manifest.internal

import com.davils.kaddon.manifest.codec.MalformedReason
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import com.davils.krypt.jose.JsonValue

private const val SNIPPET_LENGTH: Int = 32

internal class Members(private val value: JsonValue.Object, private val at: String, known: Set<String>) {
    init {
        val unknown = value.names.firstOrNull { name -> name !in known }
        if (unknown != null) {
            throw Refusal(MalformedReason.UnknownMember, pathOf(at, SafeText.quoted(unknown, SNIPPET_LENGTH)))
        }
    }

    fun text(name: String): String =
        optionalText(name) ?: throw Refusal(MalformedReason.MissingMember, pathOf(at, name))

    fun optionalText(name: String): String? = value[name]?.let { found -> textOf(found, pathOf(at, name)) }

    fun flag(name: String): Boolean {
        val found = value[name] ?: return false
        val flag = found as? JsonValue.Bool ?: throw Refusal(MalformedReason.WrongType, pathOf(at, name))
        return flag.isTrue
    }

    fun texts(name: String): List<String> =
        itemsOf(name).mapIndexed { index, item -> textOf(item, "${pathOf(at, name)}[$index]") }

    fun objects(name: String, known: Set<String>): List<Members> =
        itemsOf(name).mapIndexed { index, item -> membersOf(item, "${pathOf(at, name)}[$index]", known) }

    fun member(name: String, known: Set<String>): Members? =
        value[name]?.let { found -> membersOf(found, pathOf(at, name), known) }

    private fun itemsOf(name: String): List<JsonValue> {
        val found = value[name] ?: return emptyList()
        val array = found as? JsonValue.Array ?: throw Refusal(MalformedReason.WrongType, pathOf(at, name))
        return array.items
    }
}

internal fun membersOf(value: JsonValue, at: String, known: Set<String>): Members {
    val found = value as? JsonValue.Object ?: throw Refusal(MalformedReason.WrongType, at)
    return Members(found, at, known)
}

private fun textOf(value: JsonValue, at: String): String {
    val text = value as? JsonValue.Text ?: throw Refusal(MalformedReason.WrongType, at)
    return text.value
}

private fun pathOf(at: String, name: String): String {
    if (at.isEmpty()) return name
    return "$at.$name"
}
