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

package com.davils.kaddon.process.client

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.archive.archiveReader
import com.davils.kaddon.testing.TestArchives
import com.davils.kaddon.testing.TestManifests
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.kheck.LogLevel
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.io.bytestring.ByteString

class ClientConfigurationTest : FunSpec({
    test("trusts by default only the archive whose digest the server sent, shares nothing and logs from info") {
        val archives = TestArchives.create()
        val reader = archiveReader()
        val bytes = archives.archive(TestManifests.manifest("com.acme.billing"))
        val archive = checkNotNull(reader.read(ArchiveSource.of(bytes)).getOrNull()) { "Not read" }
        val pinned = ClientConfiguration.verifier(archive.digest)
        reader.verify(archive, pinned).shouldBeInstanceOf<Outcome.Success<*>>()
        val other = ClientConfiguration.verifier(ArchiveDigest.of(ByteString(ByteArray(ArchiveDigest.SIZE))))
        reader.verify(archive, other).shouldBeInstanceOf<Outcome.Failure<*>>()
        ClientConfiguration.sharedPackages.shouldBeEmpty()
        ClientConfiguration.level shouldBe LogLevel.Info
        ClientConfiguration.toString() shouldBe "ClientConfiguration.Default"
    }
})
