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

package com.davils.kaddon.loader.internal

import com.davils.kaddon.loader.space.ClassSpace
import kotlinx.coroutines.ThreadContextElement
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext

internal class ContextLoader(private val held: AtomicReference<ClassSpace?>) : ThreadContextElement<ClassLoader?> {
    override val key: CoroutineContext.Key<ContextLoader> get() = Key

    override fun updateThreadContext(context: CoroutineContext): ClassLoader? {
        val thread = Thread.currentThread()
        val previous = thread.contextClassLoader
        thread.contextClassLoader = held.get() ?: previous
        return previous
    }

    override fun restoreThreadContext(context: CoroutineContext, oldState: ClassLoader?) {
        Thread.currentThread().contextClassLoader = oldState
    }

    companion object Key : CoroutineContext.Key<ContextLoader>
}
