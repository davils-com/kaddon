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

package com.davils.kaddon.manifest.resolution

import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.ApiVersion
import com.davils.kore.core.version.SemanticVersion

/**
 * Selects a consistent set of packaged addons to load into a host.
 *
 * @since 1.0.0
 */
public interface Resolver {
    /**
     * Selects among [candidates] the addons to load next to [installed].
     *
     * @param candidates the manifests of the addons that could be loaded, several versions of one id included.
     * @param installed the addons the host holds already, each id once.
     * @param host the version of the application that embeds Kaddon, or `null` if it has none.
     * @param api the version of the API of Kaddon of the host.
     * @return the selection and the problems.
     * @since 1.0.0
     */
    public fun resolve(
        candidates: List<AddonManifest>,
        installed: List<InstalledAddon>,
        host: SemanticVersion?,
        api: SemanticVersion = ApiVersion.CURRENT,
    ): Resolution
}
