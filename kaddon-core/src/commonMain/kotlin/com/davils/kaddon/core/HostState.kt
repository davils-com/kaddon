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

package com.davils.kaddon.core

/**
 * The state of a [Host].
 *
 * @since 1.0.0
 */
public enum class HostState {
    /**
     * Described, not started yet.
     *
     * @since 1.0.0
     */
    Created,

    /**
     * Its addons are starting.
     *
     * @since 1.0.0
     */
    Starting,

    /**
     * Every installed addon started; addons may be loaded, unloaded and reloaded.
     *
     * @since 1.0.0
     */
    Running,

    /**
     * Its shutdown runs.
     *
     * @since 1.0.0
     */
    Stopping,

    /**
     * Its shutdown ended, or an addon concluded its start and every addon that had started was stopped again, as
     * [HostOutcome.Concluded] describes.
     *
     * @since 1.0.0
     */
    Stopped,

    /**
     * Its start failed; every addon that had started was stopped again.
     *
     * @since 1.0.0
     */
    Failed,
}
