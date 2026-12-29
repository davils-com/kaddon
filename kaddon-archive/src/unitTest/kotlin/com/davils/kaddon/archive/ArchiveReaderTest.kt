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

import com.davils.kaddon.archive.fixture.CLASSES
import com.davils.kaddon.archive.fixture.ENCODED_MANIFEST
import com.davils.kaddon.archive.fixture.FailingCodec
import com.davils.kaddon.archive.fixture.MANIFEST
import com.davils.kaddon.archive.fixture.ThrowingLogger
import com.davils.kaddon.archive.fixture.archiveOf
import com.davils.kaddon.archive.fixture.withScope
import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.manifest.codec.JsonManifestCodec
import com.davils.kaddon.manifest.codec.ManifestFailure
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.TestArchives
import com.davils.kaddon.testing.recorderOf
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.record.LogValue
import com.davils.kore.testing.isSafeToShow
import com.davils.krypt.primitive.Crypto
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString

private const val LIMIT: Int = 4_096
private const val EVENTS: Int = 3
private const val OWN_MANIFEST: String = "META-INF/acme/plugin.yaml"

private val UNFIT_MANIFESTS: List<String> = listOf(
    "",
    "/plugin.yaml",
    "../plugin.yaml",
    "META-INF/acme/",
    "META-INF/acme/plugin.jar",
    "META-INF/MANIFEST.MF",
    "META-INF/ACME.SF",
    "META-INF/ACME.EC",
)

private fun failing(failure: SourceFailure): ArchiveSource = ArchiveSource { Outcome.Failure(failure) }

class ArchiveReaderTest : FunSpec({
    context("the source of an archive") {
        test("is asked for at most the limit of the archive") {
            val archives = TestArchives.create()
            val bytes = archives.archive(MANIFEST, CLASSES)
            val asked = CompletableDeferred<Int>()
            val reader = archiveReader { limits { archiveBytes = LIMIT } }
            val read = reader.read { limit ->
                asked.complete(limit)
                Outcome.Success(bytes)
            }
            asked.await() shouldBe LIMIT
            read.failureOrNull() shouldBe null
        }

        test("that fails is reported with its failure") {
            val reader = archiveReader()
            SourceFailure.entries.forEach { failure ->
                reader.read(failing(failure)).failureOrNull() shouldBe ArchiveFailure.Unreadable(failure)
            }
        }

        test("that throws is reported with the class of what it threw") {
            val reader = archiveReader()
            val read = reader.read { _ -> throw IllegalStateException("secret") }
            read.failureOrNull() shouldBe ArchiveFailure.Faulted(IllegalStateException::class)
            read.failureOrNull()?.toString() shouldBe "Faulted(cause=IllegalStateException)"
        }

        test("that gives more than the limit is refused") {
            val reader = archiveReader { limits { archiveBytes = 1 } }
            val read = reader.read { _ -> Outcome.Success(ByteString(0, 0)) }
            read.failureOrNull() shouldBe ArchiveFailure.OverLimit(LimitKind.ArchiveBytes, entry = null)
            read.failureOrNull()?.toString() shouldBe "OverLimit(limit=ArchiveBytes, entry=none)"
        }

        test("of bytes the application holds refuses them beyond the limit") {
            val bytes = ByteString(0, 0)
            ArchiveSource.of(bytes).read(2) shouldBe Outcome.Success(bytes)
            ArchiveSource.of(bytes).read(1) shouldBe Outcome.Failure(SourceFailure.TooLarge)
        }
    }

    context("the manifest of an addon") {
        test("that is missing is refused") {
            val archives = TestArchives.create()
            val bytes = archives.archive(CLASSES)
            val read = archiveReader().read(ArchiveSource.of(bytes))
            read.failureOrNull() shouldBe ArchiveFailure.MissingManifest
        }

        test("that is invalid is refused with the failure of the codec") {
            val archives = TestArchives.create()
            val bytes = archives.archive(mapOf(Manifests.PATH to "{".encodeToByteString()))
            val read = archiveReader().read(ArchiveSource.of(bytes))
            val failure = read.failureOrNull()
            failure.shouldBeInstanceOf<ArchiveFailure.InvalidManifest>()
            failure.failure.shouldBeInstanceOf<ManifestFailure.Malformed>()
        }

        test("whose codec throws is refused with the class of what it threw") {
            val archives = TestArchives.create()
            val bytes = archives.archive(MANIFEST, CLASSES)
            val reader = archiveReader { codec = FailingCodec() }
            val failure = reader.read(ArchiveSource.of(bytes)).failureOrNull()
            failure shouldBe ArchiveFailure.Faulted(IllegalStateException::class)
            isSafeToShow(failure?.toString().orEmpty()) shouldBe true
        }
    }

    context("the name of the manifest") {
        test("is the one of kaddon unless the application names its own") {
            val archives = TestArchives.create()
            val named = ArchiveSource.of(archives.archive(mapOf(OWN_MANIFEST to ENCODED_MANIFEST)))
            val usual = ArchiveSource.of(archives.archive(MANIFEST))
            val reader = archiveReader { manifest = OWN_MANIFEST }
            val archive = reader.read(named).getOrNull()
            archive?.manifest shouldBe MANIFEST
            reader.read(usual).failureOrNull() shouldBe ArchiveFailure.MissingManifest
            val default = archiveReader()
            default.manifest shouldBe Manifests.PATH
            default.read(named).failureOrNull() shouldBe ArchiveFailure.MissingManifest
        }

        test("is refused where no signature could cover it or no archive could hold it") {
            UNFIT_MANIFESTS.forEach { name ->
                val refused = shouldThrow<ValidationException> { archiveReader { manifest = name } }
                val codes = refused.report.errors.map { violation -> violation.code }
                codes shouldContainExactly listOf(ViolationCodes.INVALID_MANIFEST)
            }
        }
    }

    context("a reader") {
        test("publishes what it read and what it refused and logs it") {
            withScope { scope ->
                val archives = TestArchives.create()
                val bytes = archives.archive(MANIFEST, CLASSES)
                val digest = archiveOf(bytes).digest
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, ArchiveEvent.TOPIC)
                val logger = RecordingLogger()
                val reader = archiveReader {
                    events = bus
                    this.logger = logger
                }
                val _ = reader.read(ArchiveSource.of(bytes))
                val _ = reader.read(ArchiveSource.of(archives.archive(CLASSES)))
                val _ = reader.read(failing(SourceFailure.Missing))
                val events = recorder.awaitCount(EVENTS).map { envelope -> envelope.payload }
                events[0] shouldBe ArchiveEvent.Read(digest, entries = EVENTS)
                val refused = events[1]
                refused.shouldBeInstanceOf<ArchiveEvent.Refused>()
                refused.failure shouldBe ArchiveFailure.MissingManifest
                val unreadable = ArchiveFailure.Unreadable(SourceFailure.Missing)
                events[2] shouldBe ArchiveEvent.Refused(digest = null, failure = unreadable)
                events[2].toString() shouldBe "Refused(digest=none, failure=Unreadable(failure=Missing))"
                val records = logger.records
                records.map { record -> record.level } shouldContainExactly
                    listOf(LogLevel.Debug, LogLevel.Warn, LogLevel.Warn)
                records.map { record -> record.message } shouldContainExactly listOf(
                    "An archive was read",
                    "An archive was refused",
                    "An archive was refused",
                )
                records.all { record -> record.logger.toString() == "kaddon.archive" } shouldBe true
                records[0].fields["digest"] shouldBe LogValue.Text(digest.hex)
                records[2].fields["digest"] shouldBe LogValue.Text("none")
            }
        }

        test("reads on when its logger throws") {
            val archives = TestArchives.create()
            val bytes = archives.archive(MANIFEST, CLASSES)
            listOf(ThrowingLogger(isChildThrowing = true), ThrowingLogger(isChildThrowing = false)).forEach { logger ->
                val reader = archiveReader { this.logger = logger }
                reader.read(ArchiveSource.of(bytes)).failureOrNull() shouldBe null
                reader.read(ArchiveSource.of(ByteString())).failureOrNull() shouldBe ArchiveFailure.MissingManifest
            }
        }

        test("keeps its limits and codec and shows its limits") {
            val codec = JsonManifestCodec()
            val reader = archiveReader {
                crypto = Crypto()
                events = null
                this.codec = codec
                limits { depth = 2 }
            }
            reader.codec shouldBe codec
            reader.limits.depth shouldBe 2
            reader.toString() shouldBe "ArchiveReader(${reader.limits})"
            archiveReader().limits shouldBe ArchiveLimits.DEFAULT
        }

        test("with an invalid limit is refused") {
            val refusal = shouldThrow<ValidationException> { archiveReader { limits { depth = 0 } } }
            refusal.report.errors.map { violation -> violation.path.toString() } shouldBe listOf("limits.depth")
        }

        test("cannot be changed once it is built") {
            val builder = ArchiveReaderBuilder()
            val _ = builder.build()
            shouldThrow<IllegalStateException> { builder.codec = JsonManifestCodec() }
            shouldThrow<IllegalStateException> { builder.events = null }
            shouldThrow<IllegalStateException> { builder.logger = RecordingLogger() }
            shouldThrow<IllegalStateException> { builder.crypto = builder.crypto }
            shouldThrow<IllegalStateException> { builder.limits {} }
        }
    }
})
