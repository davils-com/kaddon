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

package com.davils.kaddon.loader

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.archive.ArchiveFailure
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.core.LoadFailure
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.loader.fixture.checkEquality
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.core.version.SemanticVersionRange
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val QUOTED_A: String = "\"a\""
private const val QUOTED_CLASS: String = "\"a.B\""
private const val DIGEST_SIZE: Int = 32

private val BILLING: AddonId = AddonId("addons.billing")
private val BASE: AddonId = AddonId("addons.base")
private val FIRST: ArchiveDigest = ArchiveDigest.of(ByteString(ByteArray(DIGEST_SIZE) { _ -> 1 }))
private val SECOND: ArchiveDigest = ArchiveDigest.of(ByteString(ByteArray(DIGEST_SIZE) { _ -> 2 }))
private val ONE: SemanticVersionRange = SemanticVersionRange.caret(SemanticVersion(major = 1, minor = 0, patch = 0))
private val TWO: SemanticVersionRange = SemanticVersionRange.caret(SemanticVersion(major = 2, minor = 0, patch = 0))

private fun timeoutsOf(release: Duration, poll: Duration): Timeouts {
    val builder = TimeoutsBuilder()
    builder.release = release
    builder.poll = poll
    return builder.build()
}

class LoaderValuesTest : FunSpec({
    context("the failures of a load") {
        test("are equal by their values and shown without secrets") {
            checkEquality(
                ArchiveLoadFailure.NotRead(ArchiveFailure.Malformed),
                ArchiveLoadFailure.NotRead(ArchiveFailure.Malformed),
                ArchiveLoadFailure.NotRead(ArchiveFailure.Encrypted),
            )
            checkEquality(
                ArchiveLoadFailure.NotVerified(VerificationFailure.Unsigned),
                ArchiveLoadFailure.NotVerified(VerificationFailure.Unsigned),
                ArchiveLoadFailure.NotVerified(VerificationFailure.Malformed),
            )
            checkEquality(
                ArchiveLoadFailure.IncompatibleApi(ONE),
                ArchiveLoadFailure.IncompatibleApi(ONE),
                ArchiveLoadFailure.IncompatibleApi(TWO),
            )
            checkEquality(
                ArchiveLoadFailure.IncompatibleHost(ONE),
                ArchiveLoadFailure.IncompatibleHost(ONE),
                ArchiveLoadFailure.IncompatibleHost(TWO),
            )
            checkEquality(
                ArchiveLoadFailure.Duplicate(BILLING),
                ArchiveLoadFailure.Duplicate(BILLING),
                ArchiveLoadFailure.Duplicate(BASE),
            )
            checkEquality(
                ArchiveLoadFailure.Busy(BILLING),
                ArchiveLoadFailure.Busy(BILLING),
                ArchiveLoadFailure.Busy(BASE),
            )
            checkEquality(
                ArchiveLoadFailure.MissingDependency(addon = BILLING, dependency = BASE),
                ArchiveLoadFailure.MissingDependency(addon = BILLING, dependency = BASE),
                ArchiveLoadFailure.MissingDependency(addon = BASE, dependency = BASE),
                ArchiveLoadFailure.MissingDependency(addon = BILLING, dependency = BILLING),
            )
            checkEquality(
                ArchiveLoadFailure.IncompatibleDependency(addon = BILLING, dependency = BASE),
                ArchiveLoadFailure.IncompatibleDependency(addon = BILLING, dependency = BASE),
                ArchiveLoadFailure.IncompatibleDependency(addon = BASE, dependency = BASE),
                ArchiveLoadFailure.IncompatibleDependency(addon = BILLING, dependency = BILLING),
            )
            checkEquality(
                ArchiveLoadFailure.Conflict(QUOTED_A, PackageConflict.Platform),
                ArchiveLoadFailure.Conflict(QUOTED_A, PackageConflict.Platform),
                ArchiveLoadFailure.Conflict("\"b\"", PackageConflict.Platform),
                ArchiveLoadFailure.Conflict(QUOTED_A, PackageConflict.Shared),
            )
            checkEquality(
                ArchiveLoadFailure.InvalidEntry(EntryProblem.Missing),
                ArchiveLoadFailure.InvalidEntry(EntryProblem.Missing),
                ArchiveLoadFailure.InvalidEntry(EntryProblem.Abstract),
            )
            checkEquality(
                ArchiveLoadFailure.EntryFailed(IllegalStateException::class),
                ArchiveLoadFailure.EntryFailed(IllegalStateException::class),
                ArchiveLoadFailure.EntryFailed(IllegalArgumentException::class),
            )
            checkEquality(
                ArchiveLoadFailure.WrongAddon(expected = BILLING, actual = BASE),
                ArchiveLoadFailure.WrongAddon(expected = BILLING, actual = BASE),
                ArchiveLoadFailure.WrongAddon(expected = BASE, actual = BASE),
                ArchiveLoadFailure.WrongAddon(expected = BILLING, actual = BILLING),
            )
            checkEquality(
                ArchiveLoadFailure.NotLoaded(LoadFailure.NotRunning),
                ArchiveLoadFailure.NotLoaded(LoadFailure.NotRunning),
                ArchiveLoadFailure.NotLoaded(LoadFailure.Reentrant),
            )
        }

        test("are shown by their names and values") {
            val shown = listOf(
                ArchiveLoadFailure.NotRead(ArchiveFailure.Malformed),
                ArchiveLoadFailure.NotVerified(VerificationFailure.Unsigned),
                ArchiveLoadFailure.RequiresProcess,
                ArchiveLoadFailure.IncompatibleApi(ONE),
                ArchiveLoadFailure.IncompatibleHost(ONE),
                ArchiveLoadFailure.Duplicate(BILLING),
                ArchiveLoadFailure.Busy(BILLING),
                ArchiveLoadFailure.MissingDependency(addon = BILLING, dependency = BASE),
                ArchiveLoadFailure.IncompatibleDependency(addon = BILLING, dependency = BASE),
                ArchiveLoadFailure.MalformedJarManifest,
                ArchiveLoadFailure.Conflict(QUOTED_A, PackageConflict.Platform),
                ArchiveLoadFailure.UnreadableSigners,
                ArchiveLoadFailure.InvalidEntry(EntryProblem.Missing),
                ArchiveLoadFailure.WrongAddon(expected = BILLING, actual = BASE),
                ArchiveLoadFailure.NotLoaded(LoadFailure.NotRunning),
            ).map(ArchiveLoadFailure::toString)
            shown shouldBe listOf(
                "NotRead(failure=Malformed)",
                "NotVerified(failure=Unsigned)",
                "RequiresProcess",
                "IncompatibleApi(api=$ONE)",
                "IncompatibleHost(host=$ONE)",
                "Duplicate(addon=addons.billing)",
                "Busy(addon=addons.billing)",
                "MissingDependency(addon=addons.billing, dependency=addons.base)",
                "IncompatibleDependency(addon=addons.billing, dependency=addons.base)",
                "MalformedJarManifest",
                "Conflict(packageName=\"a\", conflict=Platform)",
                "UnreadableSigners",
                "InvalidEntry(problem=Missing)",
                "WrongAddon(expected=addons.billing, actual=addons.base)",
                "NotLoaded(failure=${LoadFailure.NotRunning})",
            )
        }
    }

    context("the events of a loader") {
        test("are equal by their values and shown by them") {
            val refused = LoaderEvent.Refused(FIRST, ArchiveLoadFailure.RequiresProcess)
            checkEquality(
                refused,
                LoaderEvent.Refused(FIRST, ArchiveLoadFailure.RequiresProcess),
                LoaderEvent.Refused(SECOND, ArchiveLoadFailure.RequiresProcess),
                LoaderEvent.Refused(FIRST, ArchiveLoadFailure.MalformedJarManifest),
            )
            refused.toString() shouldBe "Refused(digest=$FIRST, failure=RequiresProcess)"
            val denied = LoaderEvent.Denied(addon = BILLING, className = QUOTED_CLASS, denials = 1)
            checkEquality(
                denied,
                LoaderEvent.Denied(addon = BILLING, className = QUOTED_CLASS, denials = 1),
                LoaderEvent.Denied(addon = BASE, className = QUOTED_CLASS, denials = 1),
                LoaderEvent.Denied(addon = BILLING, className = "\"a.C\"", denials = 1),
                LoaderEvent.Denied(addon = BILLING, className = QUOTED_CLASS, denials = 2),
            )
            denied.toString() shouldBe "Denied(addon=addons.billing, className=\"a.B\", denials=1)"
            val collected = LoaderEvent.Collected(BILLING, FIRST)
            checkEquality(
                collected,
                LoaderEvent.Collected(BILLING, FIRST),
                LoaderEvent.Collected(BASE, FIRST),
                LoaderEvent.Collected(BILLING, SECOND),
            )
            collected.toString() shouldBe "Collected(addon=addons.billing, digest=$FIRST)"
            val retained = LoaderEvent.Retained(BILLING, FIRST)
            checkEquality(
                retained,
                LoaderEvent.Retained(BILLING, FIRST),
                LoaderEvent.Retained(BASE, FIRST),
                LoaderEvent.Retained(BILLING, SECOND),
            )
            retained.toString() shouldBe "Retained(addon=addons.billing, digest=$FIRST)"
            LoaderEvent.TOPIC.name.toString() shouldBe "kaddon.loader"
        }
    }

    context("the timeouts of a loader") {
        test("have defaults and are equal by their values") {
            TimeoutsBuilder().build() shouldBe Timeouts.DEFAULT
            Timeouts.DEFAULT.release shouldBe 1.minutes
            Timeouts.DEFAULT.poll shouldBe 1.seconds
            checkEquality(
                timeoutsOf(release = 1.seconds, poll = 1.milliseconds),
                timeoutsOf(release = 1.seconds, poll = 1.milliseconds),
                timeoutsOf(release = 2.seconds, poll = 1.milliseconds),
                timeoutsOf(release = 1.seconds, poll = 2.milliseconds),
            )
            Timeouts.DEFAULT.toString() shouldBe "Timeouts(release=1m, poll=1s)"
        }

        test("are accepted at their bounds and refused beyond them") {
            timeoutsOf(release = Limits.MAX_RELEASE_TIMEOUT, poll = Limits.MAX_RELEASE_TIMEOUT).poll shouldBe 1.hours
            listOf(
                Duration.ZERO to 1.milliseconds,
                Limits.MAX_RELEASE_TIMEOUT + 1.milliseconds to 1.milliseconds,
                1.seconds to Duration.ZERO,
                1.seconds to 2.seconds,
            ).forEach { (release, poll) ->
                val refusal = shouldThrow<ValidationException> { timeoutsOf(release = release, poll = poll) }
                refusal.report.errors.all { violation -> violation.code == ViolationCodes.INVALID_TIMEOUT } shouldBe
                    true
            }
        }
    }
})
