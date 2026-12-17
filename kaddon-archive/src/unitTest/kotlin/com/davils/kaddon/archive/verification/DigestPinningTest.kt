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

package com.davils.kaddon.archive.verification

import com.davils.kaddon.archive.fixture.CLASSES
import com.davils.kaddon.archive.fixture.MANIFEST
import com.davils.kaddon.archive.fixture.archiveOf
import com.davils.kaddon.testing.TestArchives
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class DigestPinningTest : FunSpec({
    context("pinning digests") {
        test("accepts an archive whose digest is pinned, whoever signed it") {
            val archives = TestArchives.create()
            val archive = archiveOf(archives.archive(MANIFEST, CLASSES))
            val pinning = DigestPinning(DigestAllowlist.of(setOf(archive.digest)))
            pinning.verify(archive).getOrNull() shouldBe
                Verification(digest = archive.digest, signers = emptyList(), verifier = "pinned", isVerified = true)
            pinning.toString() shouldBe "DigestPinning"
        }

        test("refuses an archive whose digest is not pinned") {
            val archives = TestArchives.create()
            val archive = archiveOf(archives.archive(MANIFEST, CLASSES))
            val pinning = DigestPinning(DigestAllowlist.of(emptySet()))
            pinning.verify(archive).failureOrNull() shouldBe VerificationFailure.NotPinned
        }

        test("refuses an archive when the allowlist throws") {
            val archives = TestArchives.create()
            val archive = archiveOf(archives.archive(MANIFEST, CLASSES))
            val pinning = DigestPinning { _ -> error("secret") }
            pinning.verify(archive).failureOrNull() shouldBe VerificationFailure.Faulted(IllegalStateException::class)
        }
    }
})
