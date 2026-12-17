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

package com.davils.kaddon.testing

import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.version.SemanticVersion

/**
 * The identity of every host that [testHost] creates.
 *
 * @since 1.0.0
 */
public object TestHosts {
    /**
     * The name of a test host.
     *
     * @since 1.0.0
     */
    public const val NAME: String = "test-host"

    /**
     * The version of a test host.
     *
     * @since 1.0.0
     */
    public val VERSION: SemanticVersion = SemanticVersion(major = 1, minor = 0, patch = 0)

    /**
     * The instance of a test host, the same for every host so that what it reports can be compared.
     *
     * @since 1.0.0
     */
    public val INSTANCE: UuidV7 = UuidV7.parse("019ad1e0-0000-7000-8000-000000000001")
}
