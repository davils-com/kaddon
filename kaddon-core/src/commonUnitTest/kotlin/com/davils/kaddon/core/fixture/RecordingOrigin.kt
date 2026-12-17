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

package com.davils.kaddon.core.fixture

import com.davils.kaddon.core.addon.AddonOrigin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.coroutines.CoroutineContext

internal class RecordingOrigin(name: String = "archive") : AddonOrigin {
    val entered: MutableStateFlow<Int> = MutableStateFlow(0)
    val released: MutableStateFlow<Int> = MutableStateFlow(0)

    override val description: String = "sha256:$name"

    override val context: CoroutineContext = Marked(name)

    override fun <T> enter(block: () -> T): T {
        entered.update { count -> count + 1 }
        return block()
    }

    override suspend fun release() {
        released.update { count -> count + 1 }
    }
}
