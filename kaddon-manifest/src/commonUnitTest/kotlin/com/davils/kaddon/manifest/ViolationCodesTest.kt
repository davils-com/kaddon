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

package com.davils.kaddon.manifest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val BYTES: Int = 65_536
private const val DEPTH: Int = 8
private const val ENTRIES: Int = 256

class ViolationCodesTest : FunSpec({
    context("the violation codes") {
        test("keep their values") {
            val codes = listOf(
                ViolationCodes.INVALID_ID to "kaddon.manifest.invalid-id",
                ViolationCodes.INVALID_VERSION to "kaddon.manifest.invalid-version",
                ViolationCodes.INVALID_RANGE to "kaddon.manifest.invalid-range",
                ViolationCodes.INVALID_ISOLATION to "kaddon.manifest.invalid-isolation",
                ViolationCodes.INVALID_CAPABILITY to "kaddon.manifest.invalid-capability",
                ViolationCodes.INVALID_TEXT to "kaddon.manifest.invalid-text",
                ViolationCodes.INVALID_LICENSE to "kaddon.manifest.invalid-license",
                ViolationCodes.INVALID_URL to "kaddon.manifest.invalid-url",
                ViolationCodes.INVALID_ENTRY to "kaddon.manifest.invalid-entry",
                ViolationCodes.INVALID_EXPORT to "kaddon.manifest.invalid-export",
                ViolationCodes.DUPLICATE_EXPORT to "kaddon.manifest.duplicate-export",
                ViolationCodes.DUPLICATE_DEPENDENCY to "kaddon.manifest.duplicate-dependency",
                ViolationCodes.DUPLICATE_CAPABILITY to "kaddon.manifest.duplicate-capability",
                ViolationCodes.SELF_DEPENDENCY to "kaddon.manifest.self-dependency",
                ViolationCodes.TOO_MANY_ENTRIES to "kaddon.manifest.too-many-entries",
            )
            codes.forEach { (code, value) -> code.value shouldBe value }
            codes.map { (code, _) -> code }.toSet().size shouldBe codes.size
        }
    }

    context("the limits and the places of a manifest") {
        test("keep their values") {
            Limits.MAX_BYTES shouldBe BYTES
            Limits.MAX_DEPTH shouldBe DEPTH
            Limits.MAX_ENTRIES shouldBe ENTRIES
            Limits.MAX_CANDIDATES shouldBe com.davils.kaddon.core.Limits.MAX_ADDONS
            Manifests.PATH shouldBe "META-INF/kaddon/addon.json"
            Manifests.SCHEMA shouldBe 1
        }
    }
})
