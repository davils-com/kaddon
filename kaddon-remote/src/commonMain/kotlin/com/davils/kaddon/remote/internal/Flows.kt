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

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformWhile

internal fun <T> Flow<T>.until(end: Flow<*>): Flow<T> {
    val items = map<T, Item<T>> { value -> Item.Value(value) }
    val ends = end.map<Any?, Item<T>> { Item.End }
    val merged = merge(items, ends).buffer(Channel.RENDEZVOUS)
    return merged.transformWhile { item ->
        when (item) {
            is Item.Value -> emit(item.value)
            Item.End -> Unit
        }
        item is Item.Value
    }
}
