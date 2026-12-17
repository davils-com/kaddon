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

package com.davils.kaddon.loader.fixture

import com.davils.kaddon.archive.ArchiveSource
import com.davils.kaddon.core.Host
import com.davils.kaddon.core.addon.AddonHandle
import com.davils.kaddon.loader.ArchiveLoadFailure
import com.davils.kaddon.loader.ArchiveLoader
import com.davils.kaddon.loader.LoaderEvent
import com.davils.kaddon.testing.TestArchives
import com.davils.konfetti.testing.EventRecorder
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.getOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.io.bytestring.ByteString

internal class Bench(
    val scope: CoroutineScope,
    val host: Host,
    val loader: ArchiveLoader,
    val archives: TestArchives,
    val events: EventRecorder<LoaderEvent>,
) {
    suspend fun load(bytes: ByteString): Outcome<AddonHandle, ArchiveLoadFailure> = loader.load(ArchiveSource.of(bytes))

    suspend fun loaded(bytes: ByteString): AddonHandle {
        val loaded = load(bytes)
        return checkNotNull(loaded.getOrNull()) { "Not loaded: $loaded" }
    }

    suspend fun refusal(bytes: ByteString): ArchiveLoadFailure? = load(bytes).failureOrNull()
}
