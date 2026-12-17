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

package com.davils.kaddon.core.addon

/**
 * The state of an addon in a host.
 *
 * @since 1.0.0
 */
public enum class AddonState {
    /**
     * Installed or loaded, not started yet.
     *
     * @since 1.0.0
     */
    Installed,

    /**
     * Its start runs.
     *
     * @since 1.0.0
     */
    Starting,

    /**
     * It started and runs.
     *
     * @since 1.0.0
     */
    Running,

    /**
     * It is being stopped.
     *
     * @since 1.0.0
     */
    Stopping,

    /**
     * It stopped; its instance is no longer handed out.
     *
     * @since 1.0.0
     */
    Stopped,

    /**
     * Its start failed, or a coroutine in its scope failed while it ran. A failed start is final; an addon that
     * failed while it ran returns to [Running] when it calls [AddonContext.recovered].
     *
     * @since 1.0.0
     */
    Failed,

    /**
     * It was unloaded: nothing of it is reachable from the host any more, and its origin was released.
     *
     * @since 1.0.0
     */
    Unloaded,
}
