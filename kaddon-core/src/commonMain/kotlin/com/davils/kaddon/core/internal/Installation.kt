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

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonOrigin
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.validation.Validatable
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

internal class Installation<C : Validatable, I : Any>(
    val addon: Addon<*, C, I>,
    private val configuration: C,
    val origin: AddonOrigin,
) {
    fun record(host: HostIdentity): Member<C, I> {
        val recording = Recording<C, I>(configuration = configuration, host = host, id = addon.id)
        val context = isolated { origin.context }
        val outcome = isolated { origin.enter { addon.setup(recording) } }
        recording.seal()
        val failure = context.exceptionOrNull() ?: outcome.exceptionOrNull()
        return Member(
            installation = this,
            recording = recording,
            failure = failure,
            originContext = confinedOf(context),
        )
    }

    private companion object {
        fun confinedOf(context: Result<CoroutineContext>): CoroutineContext {
            val found = context.getOrNull() ?: return EmptyCoroutineContext
            return confined(found)
        }

        fun confined(context: CoroutineContext): CoroutineContext {
            val detached = context.minusKey(Job).minusKey(ContinuationInterceptor)
            return detached.minusKey(CoroutineExceptionHandler)
        }
    }
}
