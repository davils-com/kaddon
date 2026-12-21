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

package com.davils.kaddon.core

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.minutes

class ViolationCodesTest : FunSpec({
    context("the violation codes") {
        test("keep their values") {
            val codes = listOf(
                ViolationCodes.INVALID_NAME to "kaddon.core.invalid-name",
                ViolationCodes.MISSING_IDENTITY to "kaddon.core.missing-identity",
                ViolationCodes.MISSING_VERSION to "kaddon.core.missing-version",
                ViolationCodes.INVALID_TIMEOUT to "kaddon.core.invalid-timeout",
                ViolationCodes.INVALID_LIMIT to "kaddon.core.invalid-limit",
                ViolationCodes.TOO_MANY_ADDONS to "kaddon.core.too-many-addons",
                ViolationCodes.DUPLICATE_ADDON to "kaddon.core.duplicate-addon",
                ViolationCodes.MISSING_ADDON to "kaddon.core.missing-addon",
                ViolationCodes.ADDON_CYCLE to "kaddon.core.addon-cycle",
                ViolationCodes.INVALID_SETUP to "kaddon.core.invalid-setup",
                ViolationCodes.TOO_MANY_DECLARATIONS to "kaddon.core.too-many-declarations",
                ViolationCodes.DUPLICATE_POINT to "kaddon.core.duplicate-point",
                ViolationCodes.UNKNOWN_POINT to "kaddon.core.unknown-point",
                ViolationCodes.WRONG_EXTENSION_TYPE to "kaddon.core.wrong-extension-type",
                ViolationCodes.SINGLE_TAKEN to "kaddon.core.single-taken",
                ViolationCodes.DUPLICATE_KEY to "kaddon.core.duplicate-key",
                ViolationCodes.TOO_MANY_EXTENSIONS to "kaddon.core.too-many-extensions",
                ViolationCodes.DUPLICATE_PIPELINE to "kaddon.core.duplicate-pipeline",
                ViolationCodes.UNKNOWN_PIPELINE to "kaddon.core.unknown-pipeline",
                ViolationCodes.WRONG_PIPELINE_TYPE to "kaddon.core.wrong-pipeline-type",
                ViolationCodes.TOO_MANY_INTERCEPTORS to "kaddon.core.too-many-interceptors",
                ViolationCodes.INVALID_PHASES to "kaddon.core.invalid-phases",
                ViolationCodes.DUPLICATE_SERVICE to "kaddon.core.duplicate-service",
                ViolationCodes.TOO_MANY_SERVICES to "kaddon.core.too-many-services",
                ViolationCodes.INVALID_REASON to "kaddon.core.invalid-reason",
                ViolationCodes.CONCLUDE_OUTSIDE_START to "kaddon.core.conclude-outside-start",
                ViolationCodes.ALREADY_CONCLUDED to "kaddon.core.already-concluded",
            )
            codes.forEach { (code, value) -> code.value shouldBe value }
            codes.map { (code, _) -> code }.toSet().size shouldBe codes.size
        }
    }

    context("the limits") {
        test("bound every timeout by ten minutes") {
            Limits.MAX_TIMEOUT shouldBe 10.minutes
        }
    }
})
