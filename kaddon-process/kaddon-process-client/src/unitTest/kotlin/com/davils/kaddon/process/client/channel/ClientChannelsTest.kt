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

package com.davils.kaddon.process.client.channel

import com.davils.kaddon.process.client.fixture.ECHO
import com.davils.kaddon.process.client.fixture.TICKS
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.emptyFlow

class ClientChannelsTest : FunSpec({
    test("shows the names of served and published channels") {
        val served = ServedChannel(ECHO) { request -> request }
        val published = PublishedChannel(TICKS, emptyFlow())
        served.toString() shouldBe "ServedChannel(test.echo)"
        published.toString() shouldBe "PublishedChannel(test.ticks)"
        served.handler("hello") shouldBe "hello"
        ClientChannels.SERVED.name shouldBe "kaddon.process.client.served"
        ClientChannels.PUBLISHED.name shouldBe "kaddon.process.client.published"
    }
})
