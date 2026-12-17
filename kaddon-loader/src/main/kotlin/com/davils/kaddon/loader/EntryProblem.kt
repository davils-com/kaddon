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
 * Why the entry point a manifest names cannot start an addon.
 *
 * @since 1.0.0
 */
public enum class EntryProblem {
    /**
     * The archive holds no class of that name.
     *
     * @since 1.0.0
     */
    Missing,

    /**
     * The name belongs to a class the class space does not define itself, such as a class of the JDK, of a shared
     * package or of a dependency; the entry point is always a class of the archive.
     *
     * @since 1.0.0
     */
    Foreign,

    /**
     * The class is not public.
     *
     * @since 1.0.0
     */
    NotPublic,

    /**
     * The class is abstract or an interface.
     *
     * @since 1.0.0
     */
    Abstract,

    /**
     * The class does not implement [com.davils.kaddon.core.addon.AddonEntry].
     *
     * @since 1.0.0
     */
    NotAddonEntry,

    /**
     * The class has no public constructor without parameters.
     *
     * @since 1.0.0
     */
    NoPublicConstructor,
}
