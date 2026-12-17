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

import com.davils.kaddon.core.pipeline.Pipeline
import kotlin.reflect.KClass

internal fun publishPipelines(
    members: List<Member<*, *>>,
    removed: List<Member<*, *>>,
    onFailure: (String, Step, KClass<out Throwable>) -> Unit,
) {
    removed.forEach { member -> member.recording.pipelines.forEach { pipeline -> pipeline.bind(null) } }
    val byId = members.associateBy { member -> member.id }
    val positions = members.withIndex().associate { (index, member) -> member.id to index }
    val interceptions = members.flatMap { member -> member.recording.interceptions }
    val byName = interceptions.groupBy { interception -> interception.name }
    members.forEach { owner ->
        owner.recording.pipelines.forEach { pipeline ->
            val named = byName[pipeline.definition.name].orEmpty()
            val fitting = named.filter { found -> found.definition.fits(pipeline.definition) }
            val ordered = fitting.sortedWith(
                compareBy(
                    { found -> pipeline.definition.phases.indexOf(found.phase) },
                    { found -> positions.getValue(found.addon) },
                    { found -> found.sequence },
                ),
            )
            val steps = ordered.map { found -> found.stepOf(byId.getValue(found.addon)) }
            bind(pipeline, steps, owner.leases) { step, cause -> onFailure(pipeline.definition.name, step, cause) }
        }
    }
}

private fun bind(
    pipeline: Pipeline<*, *>,
    steps: List<Step>,
    owner: Leases,
    onFailure: (Step, KClass<out Throwable>) -> Unit,
) {
    pipeline.bind(PipelineRuntime(steps = steps, owner = owner, onFailure = onFailure))
}
