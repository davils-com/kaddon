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

package com.davils.kaddon.loader.internal

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.loader.LoaderEvent
import com.davils.kaddon.loader.Timeouts
import com.davils.kaddon.loader.space.ClassSpace
import com.davils.konfetti.core.publish.Emitter
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.lang.ref.PhantomReference
import java.lang.ref.ReferenceQueue
import kotlin.time.TimeSource

internal class LeakDetector(
    private val scope: CoroutineScope,
    private val timeSource: TimeSource.WithComparableMarks,
    private val timeouts: Timeouts,
    private val emitter: Emitter<LoaderEvent>,
    private val log: LoaderLog,
    private val meters: LoaderMeters,
) {
    fun watch(space: ClassSpace) {
        val queue = ReferenceQueue<ClassSpace>()
        val reference = PhantomReference(space, queue)
        val watched = Watched(addon = space.addon, digest = space.digest)
        val _ = scope.launch(NAME) { watch(reference = reference, queue = queue, watched = watched) }
    }

    private suspend fun watch(
        reference: PhantomReference<ClassSpace>,
        queue: ReferenceQueue<ClassSpace>,
        watched: Watched,
    ) {
        val mark = timeSource.markNow()
        while (queue.poll() !== reference) {
            if (mark.elapsedNow() >= timeouts.release) {
                retained(watched)
                return
            }
            delay(timeouts.poll)
        }
        collected(watched)
    }

    private fun collected(watched: Watched) {
        val _ = emitter.emit { LoaderEvent.Collected(watched.addon, watched.digest) }
        log.collected(watched.addon, watched.digest)
    }

    private fun retained(watched: Watched) {
        meters.retained(watched.addon)
        val _ = emitter.emit { LoaderEvent.Retained(watched.addon, watched.digest) }
        log.retained(watched.addon, watched.digest)
    }

    private data class Watched(val addon: AddonId, val digest: ArchiveDigest)

    private companion object {
        private val NAME: CoroutineName = CoroutineName("kaddon.loader.leaks")
    }
}
