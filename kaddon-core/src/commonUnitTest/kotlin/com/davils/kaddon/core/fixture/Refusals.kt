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

package com.davils.kaddon.core.fixture

import com.davils.kaddon.core.HostBuilder
import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.validation.violation.ViolationCode

internal fun refusalsOf(configure: HostBuilder.() -> Unit): List<Pair<String, ViolationCode>> {
    val builder = HostBuilder(UuidV7.random())
    builder.configure()
    return builder.validate().errors.map { violation -> violation.path.toString() to violation.code }
}

internal fun keyOf(id: String): String = "addons[\"$id\"]"
