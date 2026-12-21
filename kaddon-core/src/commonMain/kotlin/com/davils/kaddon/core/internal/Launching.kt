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

package com.davils.kaddon.core.internal

import com.davils.kaddon.core.HostOutcome
import com.davils.kaddon.core.StartFailure
import com.davils.kore.core.outcome.Outcome

internal class Launching(private val environment: Environment, private val lifecycle: Lifecycle) {
    suspend fun launch(members: List<Member<*, *>>): Outcome<HostOutcome, StartFailure> =
        members.firstNotNullOfOrNull { member -> startOf(member) } ?: afterStartOf(members)

    private suspend fun startOf(member: Member<*, *>): Outcome<HostOutcome, StartFailure>? {
        val conclusion = Conclusion(isAllowed = true)
        val failure = failureOf(member = member, conclusion = conclusion)
        if (failure != null) return Outcome.Failure(failure)
        val reason = conclusion.reason
        return reason?.let { found -> Outcome.Success(HostOutcome.Concluded(addon = member.id, reason = found)) }
    }

    private suspend fun failureOf(member: Member<*, *>, conclusion: Conclusion): StartFailure? {
        if (environment.shutdown.isStarted) return StartFailure.ShuttingDown
        return lifecycle.start(member = member, conclusion = conclusion)
    }

    private suspend fun afterStartOf(members: List<Member<*, *>>): Outcome<HostOutcome, StartFailure> {
        val failure = members.firstNotNullOfOrNull { member -> lifecycle.started(member) }
            ?: return Outcome.Success(HostOutcome.Running)
        return Outcome.Failure(failure)
    }
}
