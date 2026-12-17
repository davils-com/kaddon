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

package com.davils.kaddon.core.internal

import com.davils.konfetti.core.Envelope
import com.davils.konfetti.core.Event
import com.davils.konfetti.core.EventBus
import com.davils.konfetti.core.Topic
import com.davils.konfetti.core.TopicKey
import com.davils.konfetti.core.consume.Consumer
import com.davils.konfetti.core.topic.Declaration
import kotlinx.coroutines.CoroutineScope

internal class Subscription<T : Event>(
    private val key: TopicKey<T>,
    private val handler: suspend (Envelope<T>) -> Unit,
) {
    fun attach(bus: EventBus, name: String, owner: CoroutineScope, runner: CallbackRunner): Consumer {
        val topic = topicOf(bus)
        val consumption = topic.consume(name = name, owner = owner) {
            handle { envelope -> runner.run { handler(envelope) } }
        }
        return consumption.getOrThrow()
    }

    private fun topicOf(bus: EventBus): Topic<T> {
        val declaration = bus.declare(key)
        val declared = declaration.takeUnless { found -> found is Declaration.AlreadyDeclared }
        return declared?.getOrThrow() ?: bus[key]
    }
}
