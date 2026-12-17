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

package com.davils.kaddon.archive.internal

import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrElse

internal inline fun <T, R, F> Iterable<T>.traversed(transform: (T) -> Outcome<R, F>): Outcome<List<R>, F> {
    val values = map { value -> transform(value).getOrElse { failure -> return Outcome.Failure(failure) } }
    return Outcome.Success(values)
}

internal fun <T, F> outcomeOf(value: T, failure: F?): Outcome<T, F> {
    if (failure == null) return Outcome.Success(value)
    return Outcome.Failure(failure)
}
