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

package com.davils.kaddon.core.fixture

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.addon.AddonContext
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonLookup
import com.davils.kaddon.core.addon.Settings
import com.davils.kaddon.core.service.Services
import com.davils.knot.failure.FailureHandler
import com.davils.knot.shutdown.Shutdown
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.trace.Tracer
import com.davils.konfetti.core.EventBus
import com.davils.kore.core.random.Entropy
import com.davils.kore.kheck.Logger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlin.time.Clock
import kotlin.time.TimeSource

internal class ForeignContext(private val context: AddonContext) : AddonContext {
    override val host: HostIdentity get() = context.host
    override val id: AddonId get() = context.id
    override val scope: CoroutineScope get() = context.scope
    override val dispatcher: CoroutineDispatcher get() = context.dispatcher
    override val events: EventBus get() = context.events
    override val meters: MeterRegistry get() = context.meters
    override val tracer: Tracer get() = context.tracer
    override val clock: Clock get() = context.clock
    override val timeSource: TimeSource.WithComparableMarks get() = context.timeSource
    override val entropy: Entropy get() = context.entropy
    override val shutdown: Shutdown get() = context.shutdown
    override val failures: FailureHandler get() = context.failures
    override val logger: Logger get() = context.logger
    override val addons: AddonLookup get() = context.addons
    override val settings: Settings get() = context.settings
    override val services: Services get() = context.services

    override fun recovered(): Boolean = context.recovered()
}
