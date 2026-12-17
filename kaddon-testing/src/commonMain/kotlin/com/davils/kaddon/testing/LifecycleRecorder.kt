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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.testing

import com.davils.kaddon.core.addon.AddonId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.concurrency.Guard
import com.davils.kore.core.concurrency.guard

/**
 * Records the phases that addons made with [recordingAddon] go through, in the order they happen.
 *
 * One recorder may serve several addons, so that a test sees the order of their starts and stops. The recorder is
 * thread-safe.
 *
 * @constructor Creates a recorder without steps.
 * @since 1.0.0
 */
public class LifecycleRecorder {
    private val guard: Guard = guard()
    private val recorded: MutableList<LifecycleStep> = mutableListOf()

    /**
     * The steps recorded so far, oldest first; a copy that does not change afterwards.
     *
     * @since 1.0.0
     */
    public val steps: List<LifecycleStep> get() = guard.locked { recorded.immutableList() }

    /**
     * Returns the ids of the addons that went through [phase], in the order they did.
     *
     * @param phase the phase.
     * @return the ids.
     * @since 1.0.0
     */
    public fun idsIn(phase: LifecyclePhase): List<AddonId> {
        val matching = steps.filter { step -> step.phase == phase }
        return matching.map { step -> step.id }
    }

    internal fun record(id: AddonId, phase: LifecyclePhase) {
        val step = LifecycleStep(id = id, phase = phase)
        guard.locked { recorded += step }
    }

    /**
     * Shows the number of steps.
     *
     * @return the recorder as text.
     * @since 1.0.0
     */
    override fun toString(): String = "LifecycleRecorder(steps=${steps.size})"
}
