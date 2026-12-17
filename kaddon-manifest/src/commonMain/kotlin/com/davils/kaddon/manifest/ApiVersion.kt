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

import com.davils.kore.core.version.SemanticVersion

/**
 * The version of the API of Kaddon that addons are built against, which the range `api` of a manifest names.
 *
 * @since 1.0.0
 */
public object ApiVersion {
    /**
     * The version of the API of this release of Kaddon: `1.0.0`.
     *
     * @since 1.0.0
     */
    public val CURRENT: SemanticVersion = SemanticVersion(major = 1, minor = 0, patch = 0)
}
