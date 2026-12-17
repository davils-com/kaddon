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
import kotlinx.coroutines.awaitCancellation
import kotlin.coroutines.CoroutineContext

internal class BrokenOrigin(private val part: Part) : AddonOrigin {
    enum class Part { Context, Enter, Release, Hang }

    override val description: String = "broken"

    override val context: CoroutineContext
        get() {
            check(part != Part.Context) { "no context" }
            return Marked("broken")
        }

    override fun <T> enter(block: () -> T): T {
        check(part != Part.Enter) { "no entry" }
        return block()
    }

    override suspend fun release() {
        check(part != Part.Release) { "no release" }
        if (part == Part.Hang) awaitCancellation()
    }
}
