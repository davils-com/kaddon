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

package com.davils.kaddon.core.addon

import com.davils.kaddon.core.Limits
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

private const val LONGEST_PART: Int = 60
private const val ACME: String = "com.acme"

private val refused: List<String> = listOf("acme", "Com.acme", "com..acme", "com.acme-", "com.1acme", "", "com.acme.")

class AddonIdTest : FunSpec({
    context("an id") {
        test("is a reverse domain name of at least two parts") {
            AddonId(ACME).value shouldBe ACME
            AddonId("com.acme.billing-v2").toString() shouldBe "com.acme.billing-v2"
            AddonId.parseOrNull("com.acme.billing") shouldBe AddonId("com.acme.billing")
        }

        test("refuses a single part, upper case, doubled and trailing separators and a digit first") {
            refused.forEach { text ->
                AddonId.parseOrNull(text) shouldBe null
                shouldThrow<IllegalArgumentException> { AddonId(text) }
            }
        }

        test("is at most the longest id") {
            val part = "a".repeat(LONGEST_PART)
            val longest = "$part.$part.${"b".repeat(Limits.MAX_ID_LENGTH - 2 * LONGEST_PART - 2)}"
            AddonId(longest).value.length shouldBe Limits.MAX_ID_LENGTH
            AddonId.parseOrNull(longest + "c") shouldBe null
        }

        test("shows a refused id only escaped") {
            val hostile = ACME + HostileFragments.ESCAPE + HostileFragments.RIGHT_TO_LEFT_OVERRIDE
            val refusal = shouldThrow<IllegalArgumentException> { AddonId(hostile) }
            isSafeToShow(refusal.message.orEmpty()) shouldBe true
        }

        test("never accepts what it cannot show") {
            checkAll(Arb.string(maxSize = Limits.MAX_ID_LENGTH + 8)) { text ->
                val parsed = AddonId.parseOrNull(text)
                if (parsed != null) isSafeToShow(parsed.value) shouldBe true
            }
        }

        test("sorts by its text") {
            (AddonId("com.acme.a") < AddonId("com.acme.b")) shouldBe true
        }
    }
})
