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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TextsTest : FunSpec({
    context("well-formed text") {
        test("accepts surrogate pairs and refuses lone surrogates") {
            isWellFormed("") shouldBe true
            isWellFormed("a😀b") shouldBe true
            isWellFormed("\uD83D") shouldBe false
            isWellFormed("\uDE00") shouldBe false
            isWellFormed("\uD83Da") shouldBe false
            isWellFormed("\uDE00\uD83D") shouldBe false
        }

        test("bounds names and maps of text") {
            isName("", maxLength = 2) shouldBe false
            isName("ab", maxLength = 2) shouldBe true
            isText("abc", maxLength = 2) shouldBe false
            isTextMap(mapOf("k" to "v"), maxKeyLength = 1, maxValueLength = 1) shouldBe true
            isTextMap(mapOf("k" to "vv"), maxKeyLength = 1, maxValueLength = 1) shouldBe false
        }
    }
})
