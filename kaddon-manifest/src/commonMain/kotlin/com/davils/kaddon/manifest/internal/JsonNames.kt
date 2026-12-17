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

package com.davils.kaddon.manifest.internal

import com.davils.kaddon.manifest.Isolation

internal object JsonNames {
    const val API: String = "api"
    const val CAPABILITIES: String = "capabilities"
    const val DEPENDENCIES: String = "dependencies"
    const val DESCRIPTION: String = "description"
    const val ENTRY: String = "entry"
    const val EXPORTS: String = "exports"
    const val HOST: String = "host"
    const val ID: String = "id"
    const val ISOLATION: String = "isolation"
    const val LICENSE: String = "license"
    const val NAME: String = "name"
    const val OPTIONAL: String = "optional"
    const val RANGE: String = "range"
    const val SCHEMA: String = "schema"
    const val URL: String = "url"
    const val VENDOR: String = "vendor"
    const val VERSION: String = "version"

    val MANIFEST: Set<String> = setOf(
        API,
        CAPABILITIES,
        DEPENDENCIES,
        DESCRIPTION,
        ENTRY,
        EXPORTS,
        HOST,
        ID,
        ISOLATION,
        LICENSE,
        NAME,
        SCHEMA,
        VENDOR,
        VERSION,
    )

    val DEPENDENCY: Set<String> = setOf(ID, OPTIONAL, RANGE)

    val VENDOR_MEMBERS: Set<String> = setOf(NAME, URL)

    val ISOLATIONS: Map<String, Isolation> = mapOf("in-process" to Isolation.InProcess, "process" to Isolation.Process)

    fun nameOf(isolation: Isolation): String = when (isolation) {
        Isolation.InProcess -> "in-process"
        Isolation.Process -> "process"
    }
}
