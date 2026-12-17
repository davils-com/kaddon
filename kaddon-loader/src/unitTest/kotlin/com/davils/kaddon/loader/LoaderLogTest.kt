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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.loader.fixture.ThrowingLogger
import com.davils.kaddon.loader.fixture.archiveOf
import com.davils.kaddon.loader.fixture.awaitEvent
import com.davils.kaddon.loader.fixture.loaded
import com.davils.kaddon.loader.fixture.manifestOf
import com.davils.kaddon.loader.fixture.spaceOf
import com.davils.kaddon.loader.fixture.withLoader
import com.davils.kaddon.manifest.Isolation
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.TestArchives
import com.davils.kore.kheck.LogLevel
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.milliseconds

private const val BILLING: String = "addons.billing"
private const val DENIED: String = "com.davils.kaddon.loader.ArchiveLoader"

class LoaderLogTest : FunSpec({
    context("the log of a loader") {
        test("records loads, refusals, denials and released spaces with ids and names only") {
            val logger = RecordingLogger()
            withLoader(configure = { _ -> this.logger = logger }) { bench ->
                val space = bench.spaceOf(BILLING)
                shouldThrow<ClassNotFoundException> { space.loadClass(DENIED) }
                val _ = bench.refusal(bench.archiveOf(manifestOf("addons.process") { isolation = Isolation.Process }))
                val _ = bench.loader.unload(AddonId(BILLING))
                val _ = bench.awaitEvent<LoaderEvent.Collected>()
                val records = logger.records.filter { record -> record.logger.toString() == "kaddon.loader" }
                records.map { record -> record.level } shouldContainAll
                    listOf(LogLevel.Info, LogLevel.Warn, LogLevel.Debug)
                records.all { record -> isSafeToShow(record.message) } shouldBe true
                records.flatMap { record -> record.fields.keys }.toSet() shouldContainAll
                    setOf("addon", "digest", "failure", "class", "denials")
            }
        }

        test("records a released space that stays reachable as an error") {
            val logger = RecordingLogger()
            val configure: ArchiveLoaderBuilder.(TestArchives) -> Unit = { _ ->
                this.logger = logger
                timeouts {
                    release = 100.milliseconds
                    poll = 10.milliseconds
                }
            }
            withLoader(configure = configure) { bench ->
                val handle = bench.loaded(BILLING)
                val space = spaceOf(handle)
                val _ = bench.loader.unload(AddonId(BILLING))
                val _ = bench.awaitEvent<LoaderEvent.Retained>()
                logger.records.any { record -> record.level == LogLevel.Error } shouldBe true
                space.isClosed shouldBe true
            }
        }

        test("that fails never fails the loader") {
            listOf(
                ThrowingLogger(isChildThrowing = true, isEnabledThrowing = false),
                ThrowingLogger(isChildThrowing = false, isEnabledThrowing = true),
                ThrowingLogger(isChildThrowing = false, isEnabledThrowing = false),
            ).forEach { logger ->
                withLoader(configure = { _ -> this.logger = logger }) { bench ->
                    val space = bench.spaceOf(BILLING)
                    shouldThrow<ClassNotFoundException> { space.loadClass(DENIED) }
                    bench.loader.addons shouldBe setOf(AddonId(BILLING))
                }
            }
        }
    }
})
