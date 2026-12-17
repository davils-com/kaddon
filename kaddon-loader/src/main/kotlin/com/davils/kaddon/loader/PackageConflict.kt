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

package com.davils.kaddon.loader

/**
 * Why a class space may not define the classes of a package an archive holds.
 *
 * @since 1.0.0
 */
public enum class PackageConflict {
    /**
     * The package belongs to a module of the JDK.
     *
     * @since 1.0.0
     */
    Platform,

    /**
     * The package lies under `java`, `javax` or `kotlin`, which only the platform and the host define.
     *
     * @since 1.0.0
     */
    Reserved,

    /**
     * The package is shared from the host.
     *
     * @since 1.0.0
     */
    Shared,

    /**
     * A dependency of the addon exports the package, which would split it between two class spaces.
     *
     * @since 1.0.0
     */
    Dependency,
}
