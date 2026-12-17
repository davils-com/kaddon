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

package com.davils.kaddon.process.agent.internal

import com.davils.kaddon.process.agent.AgentConfiguration
import com.davils.kaddon.process.agent.AgentEnvironment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.job

internal class AgentRun(
    private val variables: (String) -> String?,
    private val connector: Connector,
    private val configuration: AgentConfiguration,
    private val dispatcher: CoroutineDispatcher,
) {
    suspend fun run() {
        val token = variables(AgentEnvironment.TOKEN)?.let(AgentEnvironment::tokenOf)
        val address = variables(AgentEnvironment.ADDRESS)?.let(AgentEnvironment::addressOf)
        if (token == null || address == null) return
        val connection = connector.connect(address) ?: return
        coroutineScope {
            val scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
            try {
                Serving(
                    scope = scope,
                    dispatcher = dispatcher,
                    configuration = configuration,
                    connection = connection,
                ).serve(token)
            } finally {
                connection.close()
                scope.cancel()
            }
        }
    }

    override fun toString(): String = "AgentRun($configuration)"
}
