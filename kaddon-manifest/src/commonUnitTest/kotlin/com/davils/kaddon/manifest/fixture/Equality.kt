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

package com.davils.kaddon.manifest.fixture

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

internal fun <T : Any> checkEquality(vararg values: T) {
    val value = values[0]
    val same = values[1]
    val others = values.drop(2)
    value shouldBe same
    value.hashCode() shouldBe same.hashCode()
    value.equals(NOTHING) shouldBe false
    others.forEach { other -> value shouldNotBe other }
}

private const val NOTHING: String = "nothing"
