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

package com.davils.kaddon.testing

import com.davils.konfetti.core.Event
import com.davils.konfetti.core.EventBus
import com.davils.konfetti.core.TopicKey
import com.davils.konfetti.testing.EventRecorder
import kotlinx.coroutines.CoroutineScope

/**
 * Records every event of the topic [key] of [bus] until [scope] ends, such as the events of a host with
 * `recorderOf(scope, host.events, AddonEvent.TOPIC)`.
 *
 * @param T the type of the events.
 * @param scope the scope the recording consumer runs in.
 * @param bus the event bus.
 * @param key the topic.
 * @return the recorder of the events.
 * @throws IllegalStateException if the topic cannot be declared on [bus].
 * @since 1.0.0
 */
public fun <T : Event> recorderOf(scope: CoroutineScope, bus: EventBus, key: TopicKey<T>): EventRecorder<T> {
    val recorder = EventRecorder<T>()
    val topic = bus.declare(key).getOrThrow()
    topic.consume(name = "recorder", owner = scope) { handle(recorder::record) }
    return recorder
}
