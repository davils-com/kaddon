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

package com.davils.kaddon.testing

import com.davils.kaddon.core.addon.AddonId

/**
 * A phase an addon went through, as a [LifecycleRecorder] recorded it.
 *
 * @property id the id of the addon.
 * @property phase the phase.
 * @since 1.0.0
 */
public class LifecycleStep(public val id: AddonId, public val phase: LifecyclePhase) {
    /**
     * Compares the id and the phase.
     *
     * @param other the object to compare with.
     * @return whether [other] is a step of the same addon in the same phase.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is LifecycleStep && id == other.id && phase == other.phase

    /**
     * Hashes the id and the phase.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(id, phase).hashCode()

    /**
     * Shows the id and the phase, such as `com.acme.billing:Start`.
     *
     * @return the step as text.
     * @since 1.0.0
     */
    override fun toString(): String = "$id:$phase"
}
