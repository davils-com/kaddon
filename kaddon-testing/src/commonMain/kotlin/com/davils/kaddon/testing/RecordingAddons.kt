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

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.Unconfigured
import com.davils.kaddon.core.addon.UnconfiguredBuilder
import com.davils.kaddon.core.addon.createAddon

/**
 * Creates an addon that records its setup, start, `started` and stop in [recorder] and requires [dependencies], so
 * that a test can check the order in which a host runs its addons.
 *
 * ```
 * val recorder = LifecycleRecorder()
 * val ledger = recordingAddon("com.acme.ledger", recorder)
 * val billing = recordingAddon("com.acme.billing", recorder, ledger)
 * ```
 *
 * The instance of the addon is [recorder].
 *
 * @param id the id of the addon, an [com.davils.kaddon.core.addon.AddonId] such as `com.acme.billing`.
 * @param recorder the recorder of the phases.
 * @param dependencies the addons the addon requires.
 * @return the addon.
 * @throws IllegalArgumentException when [id] is no [com.davils.kaddon.core.addon.AddonId].
 * @since 1.0.0
 */
public fun recordingAddon(
    id: String,
    recorder: LifecycleRecorder,
    vararg dependencies: Addon<*, *, *>,
): Addon<UnconfiguredBuilder, Unconfigured, LifecycleRecorder> = createAddon<LifecycleRecorder>(id = id) {
    dependencies.forEach { dependency -> requires(dependency) }
    val addon = this.id
    recorder.record(addon, LifecyclePhase.Setup)
    start {
        recorder.record(addon, LifecyclePhase.Start)
        recorder
    }
    started { recorder.record(addon, LifecyclePhase.Started) }
    stop { recorder.record(addon, LifecyclePhase.Stop) }
}

/**
 * Creates an addon that records its phases in [recorder] as [recordingAddon] does, requires [dependencies] and
 * concludes the start of its host with [reason] from its own start, through
 * [com.davils.kaddon.core.addon.AddonContext.conclude], so that a test can check how a host and the code around it
 * treat a concluded start, such as a second instance that hands its arguments to the running one.
 *
 * ```
 * val recorder = LifecycleRecorder()
 * val ledger = recordingAddon("com.acme.ledger", recorder)
 * val instance = concludingAddon("com.acme.instance", recorder, "instance.handoff", ledger)
 * ```
 *
 * The instance of the addon is [recorder]. Loaded into a running host, its start is refused and the load fails.
 *
 * @param id the id of the addon, an [com.davils.kaddon.core.addon.AddonId] such as `com.acme.instance`.
 * @param recorder the recorder of the phases.
 * @param reason the reason of the conclusion, such as `instance.handoff`.
 * @param dependencies the addons the addon requires.
 * @return the addon.
 * @throws IllegalArgumentException when [id] is no [com.davils.kaddon.core.addon.AddonId].
 * @since 1.1.0
 */
public fun concludingAddon(
    id: String,
    recorder: LifecycleRecorder,
    reason: String,
    vararg dependencies: Addon<*, *, *>,
): Addon<UnconfiguredBuilder, Unconfigured, LifecycleRecorder> = createAddon<LifecycleRecorder>(id = id) {
    dependencies.forEach { dependency -> requires(dependency) }
    val addon = this.id
    recorder.record(addon, LifecyclePhase.Setup)
    start {
        recorder.record(addon, LifecyclePhase.Start)
        conclude(reason)
        recorder
    }
    started { recorder.record(addon, LifecyclePhase.Started) }
    stop { recorder.record(addon, LifecyclePhase.Stop) }
}
