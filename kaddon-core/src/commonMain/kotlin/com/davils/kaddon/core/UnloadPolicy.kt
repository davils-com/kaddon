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
 * What [Host.unload] does with the addons that require the addon to unload.
 *
 * @since 1.0.0
 */
public enum class UnloadPolicy {
    /**
     * Refuses to unload an addon that other addons require, with [UnloadFailure.HasDependents].
     *
     * @since 1.0.0
     */
    Refuse,

    /**
     * Unloads every addon that requires the addon, directly or not, first, in the reverse order they started.
     *
     * @since 1.0.0
     */
    Cascade,
}
