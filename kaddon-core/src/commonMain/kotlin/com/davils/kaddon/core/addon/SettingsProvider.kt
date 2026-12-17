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
 * Hands every addon of a host its [Settings], once, when the addon starts. It is code of the application, run
 * contained: a provider that fails fails the start of the addon.
 *
 * Implementations are thread-safe.
 *
 * @since 1.0.0
 */
public fun interface SettingsProvider {
    /**
     * Returns the settings of the addon [id].
     *
     * @param id the addon.
     * @return its settings.
     * @since 1.0.0
     */
    public fun settingsOf(id: AddonId): Settings

    /**
     * The provider that hands every addon [Settings.Empty], the default of a host.
     *
     * @since 1.0.0
     */
    public object Empty : SettingsProvider {
        /**
         * Returns [Settings.Empty].
         *
         * @param id the addon.
         * @return [Settings.Empty].
         * @since 1.0.0
         */
        override fun settingsOf(id: AddonId): Settings = Settings.Empty

        /**
         * Shows the provider.
         *
         * @return `SettingsProvider.Empty`.
         * @since 1.0.0
         */
        override fun toString(): String = "SettingsProvider.Empty"
    }
}
