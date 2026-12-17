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

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.loader.Limits
import com.davils.kaddon.loader.LoaderEvent
import com.davils.konfetti.core.publish.Emitter
import com.davils.kore.core.failure.isolated
import java.util.concurrent.atomic.AtomicLong

internal class Denials(
    private val addon: AddonId,
    private val emitter: Emitter<LoaderEvent>,
    private val log: LoaderLog,
    private val meters: LoaderMeters,
) : DenialSink {
    private val count: AtomicLong = AtomicLong()

    override fun denied(className: String) {
        val denials = count.incrementAndGet()
        meters.denied(addon)
        if (denials > Limits.MAX_DENIAL_EVENTS) return
        val _ = isolated { emitter.emit { LoaderEvent.Denied(addon, className, denials) } }
        log.denied(addon = addon, className = className, denials = denials)
    }
}
