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
 * The settings the application hands one addon, as plain text by key, through the
 * [SettingsProvider] of its host. Kaddon reads no file and no environment variable: every setting comes from the
 * application.
 *
 * A setting may be a secret, so the host never shows, logs or publishes a value. Implementations are thread-safe.
 *
 * @since 1.0.0
 */
public interface Settings {
    /**
     * The keys of the settings.
     *
     * @since 1.0.0
     */
    public val keys: Set<String>

    /**
     * Returns the setting of [key].
     *
     * @param key the key.
     * @return the value, or null when there is none.
     * @since 1.0.0
     */
    public fun value(key: String): String?

    /**
     * The settings of an addon that has none.
     *
     * @since 1.0.0
     */
    public object Empty : Settings {
        /**
         * Always empty.
         *
         * @since 1.0.0
         */
        override val keys: Set<String> = emptySet()

        /**
         * Always null.
         *
         * @param key the key.
         * @return null.
         * @since 1.0.0
         */
        override fun value(key: String): String? = null

        /**
         * Shows the settings.
         *
         * @return `Settings.Empty`.
         * @since 1.0.0
         */
        override fun toString(): String = "Settings.Empty"
    }
}
