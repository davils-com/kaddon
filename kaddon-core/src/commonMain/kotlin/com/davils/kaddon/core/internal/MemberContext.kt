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

package com.davils.kaddon.core.internal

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

internal class MemberContext(
    private val environment: Environment,
    override val id: AddonId,
    override val scope: CoroutineScope,
    override val logger: Logger,
    override val settings: Settings,
    override val services: Services,
    private val recovery: (AddonContext) -> Boolean,
    private val conclusion: Conclusion,
) : AddonContext {
    override val host: HostIdentity get() = environment.identity
    override val dispatcher: CoroutineDispatcher get() = environment.dispatcher
    override val events: EventBus get() = environment.events
    override val meters: MeterRegistry get() = environment.meters
    override val tracer: Tracer get() = environment.telemetry.tracer
    override val clock: Clock get() = environment.telemetry.clock
    override val timeSource: TimeSource.WithComparableMarks get() = environment.telemetry.timeSource
    override val entropy: Entropy get() = environment.telemetry.entropy
    override val shutdown: Shutdown get() = environment.shutdown
    override val failures: FailureHandler get() = environment.failures
    override val addons: AddonLookup get() = environment.lookup

    override fun recovered(): Boolean = recovery(this)

    override fun conclude(reason: String) {
        conclusion.conclude(reason)
    }

    override fun toString(): String = "AddonContext($id)"
}
