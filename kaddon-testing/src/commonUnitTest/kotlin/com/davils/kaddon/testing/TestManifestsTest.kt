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

package com.davils.kaddon.testing

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.manifest.codec.JsonManifestCodec
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.version.SemanticVersion
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private const val BILLING: String = "com.acme.billing"

class TestManifestsTest : FunSpec({
    context("a test manifest") {
        test("has an id, a version, a name and an entry point") {
            val manifest = TestManifests.manifest(BILLING)
            manifest.id shouldBe AddonId(BILLING)
            manifest.version shouldBe SemanticVersion.parse(TestManifests.VERSION)
            manifest.name shouldBe BILLING
            manifest.entry shouldBe TestManifests.ENTRY
        }

        test("takes another version and the rest of its description") {
            val manifest = TestManifests.manifest(BILLING, version = "2.1.0") { isolation = Isolation.Process }
            manifest.version shouldBe SemanticVersion.parse("2.1.0")
            manifest.isolation shouldBe Isolation.Process
        }

        test("is encoded as the codec of the manifest reads it") {
            val manifest = TestManifests.manifest(BILLING)
            val decoded = JsonManifestCodec().decode(TestManifests.encoded(manifest))
            decoded.shouldBeInstanceOf<Outcome.Success<*>>().value shouldBe manifest
        }
    }
})
