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

package com.davils.kaddon.archive

import com.davils.kaddon.archive.fixture.checkEquality
import com.davils.kore.core.validation.report.ValidationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll

private const val GIBIBYTE: Int = 1_073_741_824
private const val MEBIBYTES: Int = 67_108_864
private const val SMALL: Int = 7
private const val MAX_ENTRIES: Int = 65_535
private const val MAX_RATIO: Int = 1_000
private const val MAX_NAME_LENGTH: Int = 1_024
private const val MAX_DEPTH: Int = 64
private const val MAX_SIGNERS: Int = 8
private const val MAX_REASON_LENGTH: Int = 256
private const val MAX_SHOWN_NAME_LENGTH: Int = 128
private const val DEFAULT_ENTRIES: Int = 10_000
private const val DEFAULT_TOTAL_BYTES: Int = 268_435_456
private const val DEFAULT_RATIO: Int = 100
private const val DEFAULT_NAME_LENGTH: Int = 512
private const val DEFAULT_DEPTH: Int = 32

private fun limitsOf(block: LimitsBuilder.() -> Unit): ArchiveLimits {
    val builder = LimitsBuilder()
    builder.block()
    return builder.build()
}

private fun smallLimits(): ArchiveLimits = limitsOf {
    archiveBytes = SMALL
    entries = SMALL
    entryBytes = SMALL
    totalBytes = SMALL
    ratio = SMALL
    nameLength = SMALL
    depth = SMALL
}

class LimitsTest : FunSpec({
    context("the limits of the module and the violation codes") {
        test("keep their values") {
            Limits.MAX_ARCHIVE_BYTES shouldBe GIBIBYTE
            Limits.MAX_ENTRIES shouldBe MAX_ENTRIES
            Limits.MAX_ENTRY_BYTES shouldBe GIBIBYTE
            Limits.MAX_TOTAL_BYTES shouldBe GIBIBYTE
            Limits.MAX_RATIO shouldBe MAX_RATIO
            Limits.MAX_NAME_LENGTH shouldBe MAX_NAME_LENGTH
            Limits.MAX_DEPTH shouldBe MAX_DEPTH
            Limits.MAX_SIGNERS shouldBe MAX_SIGNERS
            Limits.MAX_REASON_LENGTH shouldBe MAX_REASON_LENGTH
            Limits.MAX_SHOWN_NAME_LENGTH shouldBe MAX_SHOWN_NAME_LENGTH
            ViolationCodes.INVALID_LIMIT.value shouldBe "kaddon.archive.invalid-limit"
            ViolationCodes.INVALID_MANIFEST.value shouldBe "kaddon.archive.invalid-manifest"
        }
    }

    context("the default limits") {
        test("are those of a builder left alone") {
            val defaults = ArchiveLimits.DEFAULT
            defaults shouldBe limitsOf {}
            defaults.archiveBytes shouldBe MEBIBYTES
            defaults.entries shouldBe DEFAULT_ENTRIES
            defaults.entryBytes shouldBe MEBIBYTES
            defaults.totalBytes shouldBe DEFAULT_TOTAL_BYTES
            defaults.ratio shouldBe DEFAULT_RATIO
            defaults.nameLength shouldBe DEFAULT_NAME_LENGTH
            defaults.depth shouldBe DEFAULT_DEPTH
            defaults.toString() shouldBe "ArchiveLimits(archiveBytes=$MEBIBYTES, entries=10000, " +
                "entryBytes=$MEBIBYTES, totalBytes=268435456, ratio=100, nameLength=512, depth=32)"
        }
    }

    context("a limit") {
        test("is kept as it was set") {
            val limits = smallLimits()
            limits.archiveBytes shouldBe SMALL
            limits.entries shouldBe SMALL
            limits.entryBytes shouldBe SMALL
            limits.totalBytes shouldBe SMALL
            limits.ratio shouldBe SMALL
            limits.nameLength shouldBe SMALL
            limits.depth shouldBe SMALL
            checkEquality(limits, smallLimits(), ArchiveLimits.DEFAULT, limitsOf { depth = SMALL })
        }

        test("outside 1 and its maximum is refused with every problem at once") {
            val refusal = shouldThrow<ValidationException> {
                limitsOf {
                    archiveBytes = 0
                    entries = Limits.MAX_ENTRIES + 1
                    entryBytes = -1
                    totalBytes = 0
                    ratio = Limits.MAX_RATIO + 1
                    nameLength = Limits.MAX_NAME_LENGTH + 1
                    depth = Limits.MAX_DEPTH + 1
                }
            }
            val errors = refusal.report.errors
            errors.map { violation -> violation.path.toString() } shouldContainExactly listOf(
                "archiveBytes",
                "entries",
                "entryBytes",
                "totalBytes",
                "ratio",
                "nameLength",
                "depth",
            )
            errors.all { violation -> violation.code == ViolationCodes.INVALID_LIMIT } shouldBe true
        }

        test("is accepted at its bounds and refused beyond them, whatever it is") {
            checkAll(Arb.int()) { value ->
                val builder = LimitsBuilder()
                builder.depth = value
                val isAccepted = value in 1..Limits.MAX_DEPTH
                builder.validate().isValid shouldBe isAccepted
            }
        }

        test("cannot be changed once the limits are built") {
            val builder = LimitsBuilder()
            val _ = builder.build()
            shouldThrow<IllegalStateException> { builder.archiveBytes = 1 }
            shouldThrow<IllegalStateException> { builder.entries = 1 }
            shouldThrow<IllegalStateException> { builder.entryBytes = 1 }
            shouldThrow<IllegalStateException> { builder.totalBytes = 1 }
            shouldThrow<IllegalStateException> { builder.ratio = 1 }
            shouldThrow<IllegalStateException> { builder.nameLength = 1 }
            shouldThrow<IllegalStateException> { builder.depth = 1 }
        }
    }
})
