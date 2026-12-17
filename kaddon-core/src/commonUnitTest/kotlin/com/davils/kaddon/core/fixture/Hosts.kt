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

import com.davils.kaddon.core.Host
import com.davils.kaddon.core.HostBuilder
import com.davils.kaddon.core.kaddon
import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.version.SemanticVersion
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

internal const val HOST_NAME: String = "atlas"
internal const val HOST_VERSION: String = "1.4.0"
internal const val HOST_INSTANCE: String = "019ad1e0-0000-7000-8000-000000000001"

internal fun testDispatcher(dispatcher: CoroutineDispatcher = Dispatchers.Unconfined): CoroutineDispatcher = dispatcher

internal suspend fun withScope(
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    block: suspend (CoroutineScope) -> Unit,
) {
    val scope = CoroutineScope(SupervisorJob() + dispatcher)
    try {
        block(scope)
    } finally {
        scope.cancel()
    }
}

internal fun HostBuilder.named() {
    identity {
        name = HOST_NAME
        version = SemanticVersion.parse(HOST_VERSION)
    }
}

internal fun testHost(
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    configure: HostBuilder.() -> Unit,
): Host = kaddon(scope = scope, dispatcher = dispatcher, instances = { UuidV7.parse(HOST_INSTANCE) }) {
    named()
    configure()
}
