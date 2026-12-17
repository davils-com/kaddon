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

import com.davils.kaddon.archive.ArchiveFailure
import com.davils.kaddon.archive.archiveReader
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.core.LoadFailure
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonState
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.loader.fixture.EntryShape
import com.davils.kaddon.loader.fixture.INTERCEPT
import com.davils.kaddon.loader.fixture.SETUP
import com.davils.kaddon.loader.fixture.START
import com.davils.kaddon.loader.fixture.archiveOf
import com.davils.kaddon.loader.fixture.awaitEvent
import com.davils.kaddon.loader.fixture.entryClass
import com.davils.kaddon.loader.fixture.entryOf
import com.davils.kaddon.loader.fixture.manifestOf
import com.davils.kaddon.loader.fixture.plainAddon
import com.davils.kaddon.loader.fixture.plainClass
import com.davils.kaddon.loader.fixture.probed
import com.davils.kaddon.loader.fixture.registered
import com.davils.kaddon.loader.fixture.signedVerifierOf
import com.davils.kaddon.loader.fixture.withLoader
import com.davils.kaddon.loader.space.SpaceOrigin
import com.davils.kaddon.loader.visibility.SharedPackages
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.TestManifests
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.version.SemanticVersion
import com.davils.kore.core.version.SemanticVersionRange
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString

private const val BILLING: String = "addons.billing"
private const val SPACE: String = "kaddon.addons.billing"
private const val BASE: String = "addons.base"
private const val API: String = "addons.base.api"
private const val ENTRY: String = "$BILLING.Entry"
private const val API_CLASS: String = "$API.Api"
private const val HIDDEN: String = "$BASE.impl.Hidden"
private val NONE: AddonId = AddonId("addons.none")
private val SECOND: SemanticVersion = SemanticVersion(major = 2, minor = 0, patch = 0)

class ArchiveLoaderTest : FunSpec({
    context("loading an archive") {
        test("starts its addon in a class space of its own with the context class loader set") {
            withLoader { bench ->
                val probe = probed(BILLING)
                val handle = bench.loaded(bench.archiveOf(manifestOf(BILLING)))
                handle.state.value shouldBe AddonState.Running
                handle.id shouldBe AddonId(BILLING)
                val origin = handle.origin.shouldBeInstanceOf<SpaceOrigin>()
                origin.space?.name shouldBe SPACE
                bench.loader.addons shouldBe setOf(AddonId(BILLING))
                probe.loaderIn(SETUP) shouldBe SPACE
                probe.loaderIn(START) shouldBe SPACE
                val pipeline = checkNotNull(probe.pipeline.get())
                val _ = pipeline.execute(subject = "call", context = "context")
                probe.loaderIn(INTERCEPT) shouldBe SPACE
            }
        }

        test("reads the archive with the reader it was given") {
            withLoader(configure = { _ -> reader = archiveReader { limits { archiveBytes = 1 } } }) { bench ->
                val bytes = bench.archiveOf(manifestOf(BILLING))
                bench.refusal(bytes).shouldBeInstanceOf<ArchiveLoadFailure.NotRead>()
            }
        }

        test("that cannot be read is refused without an event") {
            withLoader { bench ->
                val failure = bench.refusal(ByteString(1, 2, 3))
                failure.shouldBeInstanceOf<ArchiveLoadFailure.NotRead>()
                failure.failure.shouldBeInstanceOf<ArchiveFailure>()
                bench.events.payloads.shouldBeEmpty()
            }
        }

        test("that the verifier refuses is refused and published") {
            withLoader(configure = { archives -> verifier = signedVerifierOf(archives) }) { bench ->
                val failure = bench.refusal(bench.archiveOf(manifestOf(BILLING)))
                failure shouldBe ArchiveLoadFailure.NotVerified(VerificationFailure.Unsigned)
                val refused = bench.awaitEvent<LoaderEvent.Refused>()
                refused.failure shouldBe failure
                bench.loader.addons.shouldBeEmpty()
            }
        }

        test("that is signed by a trusted signer is loaded") {
            withLoader(configure = { archives -> verifier = signedVerifierOf(archives) }) { bench ->
                val _ = probed(BILLING)
                val signed = bench.archives.sign(bench.archiveOf(manifestOf(BILLING)), bench.archives.trusted)
                val handle = bench.loaded(signed)
                val origin = handle.origin.shouldBeInstanceOf<SpaceOrigin>()
                val space = checkNotNull(origin.space)
                val entry = space.loadClass(ENTRY)
                val source = entry.protectionDomain.codeSource
                source.location.protocol shouldBe "kaddon"
                source.codeSigners.size shouldBe 1
                val path = source.codeSigners.single().signerCertPath
                val leaf = path.certificates.first()
                ByteString(leaf.encoded) shouldBe bench.archives.trusted.certificate.encoded
            }
        }
    }

    context("the manifest of an archive") {
        test("that asks for a process of its own is refused") {
            withLoader { bench ->
                val manifest = manifestOf(BILLING) { isolation = Isolation.Process }
                bench.refusal(bench.archiveOf(manifest)) shouldBe ArchiveLoadFailure.RequiresProcess
            }
        }

        test("that asks for a process of its own is loaded by a loader inside such a process") {
            withLoader(configure = { _ -> isolation = Isolation.Process }) { bench ->
                registered(BILLING) { plainAddon(BILLING) }
                val manifest = manifestOf(BILLING) { isolation = Isolation.Process }
                val handle = bench.loaded(bench.archiveOf(manifest))
                handle.id.value shouldBe BILLING
                bench.loader.isolation shouldBe Isolation.Process
            }
        }

        test("that runs in the process of the application is loaded by a loader inside an addon process too") {
            withLoader(configure = { _ -> isolation = Isolation.Process }) { bench ->
                registered(BILLING) { plainAddon(BILLING) }
                val handle = bench.loaded(bench.archiveOf(manifestOf(BILLING)))
                handle.id.value shouldBe BILLING
            }
        }

        test("that needs another api is refused") {
            withLoader { bench ->
                val range = SemanticVersionRange.caret(SECOND)
                val manifest = manifestOf(BILLING) { api = range }
                bench.refusal(bench.archiveOf(manifest)) shouldBe ArchiveLoadFailure.IncompatibleApi(range)
            }
        }

        test("that needs another host is refused, and one that accepts the host is loaded") {
            withLoader { bench ->
                val range = SemanticVersionRange.caret(SECOND)
                val refused = manifestOf(BILLING) { host = range }
                bench.refusal(bench.archiveOf(refused)) shouldBe ArchiveLoadFailure.IncompatibleHost(range)
                val _ = probed(BILLING)
                val accepted = manifestOf(BILLING) { host = SemanticVersionRange.ANY }
                bench.loaded(bench.archiveOf(accepted)).state.value shouldBe AddonState.Running
            }
        }

        test("of an addon this loader already loaded is refused") {
            withLoader { bench ->
                val _ = probed(BILLING)
                val bytes = bench.archiveOf(manifestOf(BILLING))
                val _ = bench.loaded(bytes)
                bench.refusal(bytes) shouldBe ArchiveLoadFailure.Duplicate(AddonId(BILLING))
            }
        }

        test("of an addon the host already runs is refused by the host and its space is closed") {
            withLoader { bench ->
                val _ = bench.host.load(plainAddon(BILLING))
                val _ = probed(BILLING)
                val failure = bench.refusal(bench.archiveOf(manifestOf(BILLING)))
                failure shouldBe ArchiveLoadFailure.NotLoaded(LoadFailure.Duplicate(AddonId(BILLING)))
                bench.loader.addons.shouldBeEmpty()
                bench.awaitEvent<LoaderEvent.Collected>().addon shouldBe AddonId(BILLING)
            }
        }
    }

    context("loading the same addon twice at once") {
        test("refuses the second load while the first runs, and dependents of the first while it starts") {
            withLoader { bench ->
                val entered = CompletableDeferred<Unit>()
                val gate = CompletableDeferred<Unit>()
                registered(BASE) {
                    createAddon<String>(id = BASE) {
                        start {
                            entered.complete(Unit)
                            gate.await()
                            BASE
                        }
                    }
                }
                val bytes = bench.archiveOf(manifestOf(BASE))
                val first = bench.scope.async { bench.load(bytes) }
                entered.await()
                bench.refusal(bytes) shouldBe ArchiveLoadFailure.Busy(AddonId(BASE))
                val dependent = manifestOf(BILLING) { requires(AddonId(BASE)) }
                bench.refusal(bench.archiveOf(dependent)) shouldBe
                    ArchiveLoadFailure.MissingDependency(addon = AddonId(BILLING), dependency = AddonId(BASE))
                gate.complete(Unit)
                first.await().failureOrNull() shouldBe null
            }
        }
    }

    context("the dependencies of an archive") {
        test("give it the classes of the packages they export, and nothing else") {
            withLoader { bench ->
                registered(BASE) { plainAddon(BASE) }
                val base = manifestOf(BASE) { export(API) }
                val shared = plainClass(API_CLASS)
                val hidden = plainClass(HIDDEN)
                val baseEntries = mapOf(entryOf(API_CLASS) to shared, entryOf(HIDDEN) to hidden)
                val baseHandle = bench.loaded(bench.archiveOf(base, entries = baseEntries))
                val baseSpace = checkNotNull(baseHandle.origin.shouldBeInstanceOf<SpaceOrigin>().space)
                val _ = probed(BILLING)
                val billing = manifestOf(BILLING) { requires(AddonId(BASE), SemanticVersionRange.caret(ONE)) }
                val handle = bench.loaded(bench.archiveOf(billing))
                val space = checkNotNull(handle.origin.shouldBeInstanceOf<SpaceOrigin>().space)
                space.loadClass(API_CLASS) shouldBeSameInstanceAs baseSpace.loadClass(API_CLASS)
                space.loadClass(API_CLASS) shouldBeSameInstanceAs baseSpace.loadClass(API_CLASS)
                space.getResources(entryOf(API_CLASS)).toList().size shouldBe 1
                shouldThrow<ClassNotFoundException> { space.loadClass(HIDDEN) }
                shouldThrow<ClassNotFoundException> { space.loadClass("$API.Missing") }
                space.getResource(entryOf(API_CLASS))?.protocol shouldBe "kaddon"
            }
        }

        test("that are missing or of another version are refused unless they are optional") {
            withLoader { bench ->
                val _ = bench.host.load(plainAddon("addons.code"))
                registered(BASE) { plainAddon(BASE) }
                val _ = bench.loaded(bench.archiveOf(manifestOf(BASE)))
                val missing = manifestOf(BILLING) { requires(NONE) }
                bench.refusal(bench.archiveOf(missing)) shouldBe
                    ArchiveLoadFailure.MissingDependency(addon = AddonId(BILLING), dependency = NONE)
                val newer = manifestOf(BILLING) { requires(AddonId(BASE), SemanticVersionRange.caret(SECOND)) }
                bench.refusal(bench.archiveOf(newer)) shouldBe
                    ArchiveLoadFailure.IncompatibleDependency(addon = AddonId(BILLING), dependency = AddonId(BASE))
                val _ = probed(BILLING)
                val optional = manifestOf(BILLING) {
                    optional(NONE)
                    optional(AddonId(BASE), SemanticVersionRange.caret(SECOND))
                }
                bench.loaded(bench.archiveOf(optional)).state.value shouldBe AddonState.Running
            }
        }
    }

    context("the packages of an archive") {
        test("that belong to the platform, the host, a dependency or the language are refused") {
            withLoader { bench ->
                registered(BASE) { plainAddon(BASE) }
                val _ = bench.loaded(bench.archiveOf(manifestOf(BASE) { export(API) }, entries = apiOf()))
                val manifest = manifestOf(BILLING) { requires(AddonId(BASE)) }
                val conflicts = mapOf(
                    "java.sql.Fake" to PackageConflict.Platform,
                    "java.acme.Fake" to PackageConflict.Reserved,
                    "com.davils.kaddon.core.Fake" to PackageConflict.Shared,
                    "com.davils.kaddon.core.internal.Fake" to PackageConflict.Shared,
                    "$API.Fake" to PackageConflict.Dependency,
                )
                conflicts.forEach { (name, conflict) ->
                    val bytes = bench.archiveOf(manifest, entries = mapOf(entryOf(name) to plainClass(name)))
                    val packageName = name.substringBeforeLast('.')
                    bench.refusal(bytes) shouldBe ArchiveLoadFailure.Conflict("\"$packageName\"", conflict)
                }
            }
        }

        test("are described by the main attributes and the sections of the jar manifest") {
            withLoader { bench ->
                val _ = probed(BILLING)
                val jar = """
                    |Manifest-Version: 1.0
                    |Implementation-Vendor: Acme
                    |
                    |Name: addons/billing/
                    |Implementation-Title: Billing
                    |Sealed: true
                    |
                    |
                """.trimMargin()
                val bytes = bench.archives.withEntry(
                    bench.archiveOf(manifestOf(BILLING)),
                    "META-INF/MANIFEST.MF",
                    jar.encodeToByteString(),
                )
                val handle = bench.loaded(bytes)
                val space = checkNotNull(handle.origin.shouldBeInstanceOf<SpaceOrigin>().space)
                val described = space.loadClass(ENTRY).getPackage()
                described.implementationTitle shouldBe "Billing"
                described.implementationVendor shouldBe "Acme"
                described.isSealed shouldBe true
            }
        }

        test("are not described without a jar manifest") {
            withLoader { bench ->
                val _ = probed(BILLING)
                val manifest = manifestOf(BILLING)
                val bytes = bench.archives.rawArchive(
                    listOf(
                        Manifests.PATH to TestManifests.encoded(manifest),
                        entryOf(manifest.entry) to entryClass(name = manifest.entry, id = BILLING),
                    ),
                )
                val handle = bench.loaded(bytes)
                val space = checkNotNull(handle.origin.shouldBeInstanceOf<SpaceOrigin>().space)
                val described = space.loadClass(ENTRY).getPackage()
                described.implementationTitle shouldBe null
                described.isSealed shouldBe false
            }
        }

        test("with a broken jar manifest are refused") {
            withLoader { bench ->
                val bytes = bench.archives.withEntry(
                    bench.archiveOf(manifestOf(BILLING)),
                    "META-INF/MANIFEST.MF",
                    "Manifest-Version: 1.0\nbroken\n".encodeToByteString(),
                )
                bench.refusal(bytes) shouldBe ArchiveLoadFailure.MalformedJarManifest
            }
        }
    }

    context("the entry point of an archive") {
        test("that is not a fitting class is refused") {
            withLoader { bench ->
                val problems = mapOf(
                    EntryShape.Hidden to EntryProblem.NotPublic,
                    EntryShape.Abstract to EntryProblem.Abstract,
                    EntryShape.Plain to EntryProblem.NotAddonEntry,
                    EntryShape.Private to EntryProblem.NoPublicConstructor,
                )
                problems.forEach { (shape, problem) ->
                    val bytes = bench.archiveOf(manifestOf(BILLING), shape = shape)
                    bench.refusal(bytes) shouldBe ArchiveLoadFailure.InvalidEntry(problem)
                }
                bench.loader.addons.shouldBeEmpty()
            }
        }

        test("that is missing or not in the archive is refused") {
            withLoader { bench ->
                val manifest = manifestOf(BILLING)
                val other = "$BILLING.Other"
                val missing = bench.archives.archive(manifest, mapOf(entryOf(other) to plainClass(other)))
                bench.refusal(missing) shouldBe ArchiveLoadFailure.InvalidEntry(EntryProblem.Missing)
                val foreign = manifestOf(BILLING) { entry = "com.davils.kaddon.loader.fixture.Probes" }
                bench.refusal(bench.archives.archive(foreign)) shouldBe
                    ArchiveLoadFailure.InvalidEntry(EntryProblem.Foreign)
            }
        }

        test("that fails is refused with the class of its failure") {
            withLoader { bench ->
                val failing = bench.archiveOf(manifestOf(BILLING), shape = EntryShape.Failing)
                val failure = bench.refusal(failing)
                failure shouldBe ArchiveLoadFailure.EntryFailed(IllegalStateException::class)
                checkNotNull(failure).toString() shouldBe "EntryFailed(cause=IllegalStateException)"
                val unregistered = bench.archiveOf(manifestOf("addons.unregistered"))
                bench.refusal(unregistered) shouldBe ArchiveLoadFailure.EntryFailed(IllegalStateException::class)
                val manifest = manifestOf(BILLING)
                val broken = bench.archives.archive(manifest, mapOf(entryOf(manifest.entry) to ByteString(1, 2)))
                bench.refusal(broken) shouldBe ArchiveLoadFailure.EntryFailed(ClassFormatError::class)
            }
        }

        test("that gives another addon is refused") {
            withLoader { bench ->
                registered(BILLING) { plainAddon(BASE) }
                bench.refusal(bench.archiveOf(manifestOf(BILLING))) shouldBe
                    ArchiveLoadFailure.WrongAddon(expected = AddonId(BILLING), actual = AddonId(BASE))
            }
        }
    }

    context("unloading an addon") {
        test("closes its class space, which then becomes unreachable") {
            withLoader { bench ->
                val _ = probed(BILLING)
                val handle = bench.loaded(bench.archiveOf(manifestOf(BILLING)))
                val origin = handle.origin.shouldBeInstanceOf<SpaceOrigin>()
                val report = bench.loader.unload(AddonId(BILLING))
                report.failureOrNull() shouldBe null
                origin.space shouldBe null
                bench.loader.addons.shouldBeEmpty()
                val collected = bench.awaitEvent<LoaderEvent.Collected>()
                collected.addon shouldBe AddonId(BILLING)
                collected.digest shouldBe origin.digest
            }
        }
    }

    context("an archive loader") {
        test("needs a verifier") {
            withLoader { bench ->
                val failure = shouldThrow<ValidationException> { archiveLoader(bench.host) {} }
                val codes = failure.report.errors.map { violation -> violation.code }
                codes shouldBe listOf(ViolationCodes.MISSING_VERIFIER)
            }
        }

        test("keeps what it was given") {
            withLoader { bench ->
                val logger = RecordingLogger()
                val builder = ArchiveLoaderBuilder(bench.host)
                builder.verifier shouldBe null
                builder.reader shouldBe null
                builder.verifier = bench.loader.verifier
                builder.logger = logger
                builder.logger shouldBeSameInstanceAs logger
                val loader = builder.build()
                loader.host shouldBeSameInstanceAs bench.host
                loader.verifier shouldBeSameInstanceAs bench.loader.verifier
                loader.timeouts shouldBe Timeouts.DEFAULT
                loader.isolation shouldBe Isolation.InProcess
                loader.visibility.shared shouldBe SharedPackages.DEFAULT
            }
        }

        test("shows its host, its verifier and its addons") {
            withLoader { bench ->
                bench.loader.toString() shouldContain "ArchiveLoader(host="
                bench.loader.toString() shouldContain "addons=[]"
            }
        }
    }
})

private val ONE: SemanticVersion = SemanticVersion(major = 1, minor = 0, patch = 0)

private fun apiOf(): Map<String, ByteString> = mapOf(entryOf(API_CLASS) to plainClass(API_CLASS))
