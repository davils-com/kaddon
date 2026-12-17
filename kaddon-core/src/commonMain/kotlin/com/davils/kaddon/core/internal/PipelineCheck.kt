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

import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.pipeline.Pipeline

internal class PipelineCheck(
    private val members: List<Member<*, *>>,
    private val candidates: Set<AddonId>,
    private val limit: Int,
    private val isComplete: Boolean,
) {
    private val found: MutableList<Pair<AddonId, Problem>> = mutableListOf()

    fun problems(): List<Pair<AddonId, Problem>> {
        val declarations = members.flatMap { member ->
            member.recording.pipelines.map { pipeline -> member.id to pipeline }
        }
        val byName = declarations.groupBy { (_, pipeline) -> pipeline.definition.name }
        byName.values.forEach { owners ->
            owners.drop(1).forEach { (id, pipeline) ->
                val message = "declares the pipeline ${pipeline.definition.name}, which another addon declares"
                found += id to Problem(message, ViolationCodes.DUPLICATE_PIPELINE)
            }
        }
        val interceptions = members.flatMap { member -> member.recording.interceptions }
        interceptions.groupBy { interception -> interception.name }.forEach { (name, intercepting) ->
            val owner = byName[name]?.first()
            if (owner == null) unknown(intercepting)
            if (owner != null) checkPipeline(owner.first, owner.second, intercepting)
        }
        return found.toList()
    }

    private fun unknown(intercepting: List<Interception<*, *>>) {
        if (!isComplete) return
        intercepting.forEach { interception ->
            val message = "intercepts the pipeline ${interception.name}, which no addon of the host declares"
            refuse(interception.addon, Problem(message, ViolationCodes.UNKNOWN_PIPELINE))
        }
    }

    private fun checkPipeline(owner: AddonId, pipeline: Pipeline<*, *>, intercepting: List<Interception<*, *>>) {
        val name = pipeline.definition.name
        val (fitting, misfits) = intercepting.partition { interception ->
            interception.definition.fits(pipeline.definition)
        }
        misfits.forEach { interception ->
            val message = "intercepts the pipeline $name with other classes or phases than it declares"
            blame(interception.addon, owner, Problem(message, ViolationCodes.WRONG_PIPELINE_TYPE))
        }
        val beyond = Problem(
            message = "intercepts the pipeline $name beyond its limit of $limit",
            code = ViolationCodes.TOO_MANY_INTERCEPTORS,
        )
        fitting.drop(limit).forEach { interception -> blame(interception.addon, owner, beyond) }
    }

    private fun blame(contributor: AddonId, owner: AddonId, problem: Problem) {
        val culprit = contributor.takeIf { id -> id in candidates } ?: owner
        refuse(culprit, problem)
    }

    private fun refuse(id: AddonId, problem: Problem) {
        if (id in candidates) found += id to problem
    }
}
