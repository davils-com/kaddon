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

package com.davils.kaddon.manifest

/**
 * Where a packaged addon carries its manifest and which schema it follows.
 *
 * @since 1.0.0
 */
public object Manifests {
    /**
     * The name of the entry of an addon archive that holds its manifest.
     *
     * @since 1.0.0
     */
    public const val PATH: String = "META-INF/kaddon/addon.json"

    /**
     * The only schema of a manifest this release reads and writes.
     *
     * @since 1.0.0
     */
    public const val SCHEMA: Int = 1
}
