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

import com.davils.kaddon.manifest.fixture.ALPHA
import com.davils.kaddon.manifest.fixture.BETA
import com.davils.kaddon.manifest.fixture.checkEquality
import com.davils.kaddon.manifest.fixture.idOf
import com.davils.kaddon.manifest.fixture.installedOf
import com.davils.kaddon.manifest.fixture.rangeOf
import com.davils.kaddon.manifest.fixture.versionOf
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val FIRST: String = "1.0.0"
private const val SECOND: String = "2.0.0"
private const val CARET: String = "^1.0"
private const val WIDE: String = "*"

private val alpha = idOf(ALPHA)
private val beta = idOf(BETA)
private val first = versionOf(FIRST)
private val second = versionOf(SECOND)
private val caret = rangeOf(CARET)
private val wide = rangeOf(WIDE)

class ResolutionProblemTest : FunSpec({
    context("the problems of a resolution") {
        test("are equal by every field") {
            checkEquality(
                ResolutionProblem.TooMany(count = 2, limit = 1),
                ResolutionProblem.TooMany(count = 2, limit = 1),
                ResolutionProblem.TooMany(count = 3, limit = 1),
                ResolutionProblem.TooMany(count = 2, limit = 0),
            )
            checkEquality(
                ResolutionProblem.Duplicate(id = alpha, version = first),
                ResolutionProblem.Duplicate(id = alpha, version = first),
                ResolutionProblem.Duplicate(id = beta, version = first),
                ResolutionProblem.Duplicate(id = alpha, version = second),
            )
            checkEquality(
                ResolutionProblem.HostIncompatible(id = alpha, version = first, range = caret, host = second),
                ResolutionProblem.HostIncompatible(id = alpha, version = first, range = caret, host = second),
                ResolutionProblem.HostIncompatible(id = beta, version = first, range = caret, host = second),
                ResolutionProblem.HostIncompatible(id = alpha, version = second, range = caret, host = second),
                ResolutionProblem.HostIncompatible(id = alpha, version = first, range = wide, host = second),
                ResolutionProblem.HostIncompatible(id = alpha, version = first, range = caret, host = null),
            )
            checkEquality(
                ResolutionProblem.ApiIncompatible(id = alpha, version = first, range = caret, api = second),
                ResolutionProblem.ApiIncompatible(id = alpha, version = first, range = caret, api = second),
                ResolutionProblem.ApiIncompatible(id = beta, version = first, range = caret, api = second),
                ResolutionProblem.ApiIncompatible(id = alpha, version = second, range = caret, api = second),
                ResolutionProblem.ApiIncompatible(id = alpha, version = first, range = wide, api = second),
                ResolutionProblem.ApiIncompatible(id = alpha, version = first, range = caret, api = first),
            )
        }

        test("that name a dependency are equal by every field") {
            checkEquality(
                ResolutionProblem.Missing(id = alpha, version = first, dependency = beta, range = caret),
                ResolutionProblem.Missing(id = alpha, version = first, dependency = beta, range = caret),
                ResolutionProblem.Missing(id = beta, version = first, dependency = beta, range = caret),
                ResolutionProblem.Missing(id = alpha, version = second, dependency = beta, range = caret),
                ResolutionProblem.Missing(id = alpha, version = first, dependency = alpha, range = caret),
                ResolutionProblem.Missing(id = alpha, version = first, dependency = beta, range = wide),
            )
            checkEquality(
                ResolutionProblem.Incompatible(id = alpha, version = first, dependency = beta, range = caret),
                ResolutionProblem.Incompatible(id = alpha, version = first, dependency = beta, range = caret),
                ResolutionProblem.Incompatible(id = beta, version = first, dependency = beta, range = caret),
                ResolutionProblem.Incompatible(id = alpha, version = second, dependency = beta, range = caret),
                ResolutionProblem.Incompatible(id = alpha, version = first, dependency = alpha, range = caret),
                ResolutionProblem.Incompatible(id = alpha, version = first, dependency = beta, range = wide),
            )
            checkEquality(
                ResolutionProblem.DependencyFailed(id = alpha, version = first, dependency = beta),
                ResolutionProblem.DependencyFailed(id = alpha, version = first, dependency = beta),
                ResolutionProblem.DependencyFailed(id = beta, version = first, dependency = beta),
                ResolutionProblem.DependencyFailed(id = alpha, version = second, dependency = beta),
                ResolutionProblem.DependencyFailed(id = alpha, version = first, dependency = alpha),
            )
            checkEquality(
                ResolutionProblem.Cycle(id = alpha, version = first, cycle = listOf(alpha, beta)),
                ResolutionProblem.Cycle(id = alpha, version = first, cycle = listOf(alpha, beta)),
                ResolutionProblem.Cycle(id = beta, version = first, cycle = listOf(alpha, beta)),
                ResolutionProblem.Cycle(id = alpha, version = second, cycle = listOf(alpha, beta)),
                ResolutionProblem.Cycle(id = alpha, version = first, cycle = listOf(alpha)),
            )
        }

        test("show their ids, versions and ranges") {
            val shown = listOf(
                ResolutionProblem.TooMany(count = 2, limit = 1) to "TooMany(count=2, limit=1)",
                ResolutionProblem.Duplicate(id = alpha, version = first) to "Duplicate(id=$ALPHA, version=$FIRST)",
                ResolutionProblem.HostIncompatible(id = alpha, version = first, range = caret, host = null) to
                    "HostIncompatible(id=$ALPHA, version=$FIRST, range=$caret, host=none)",
                ResolutionProblem.HostIncompatible(id = alpha, version = first, range = caret, host = second) to
                    "HostIncompatible(id=$ALPHA, version=$FIRST, range=$caret, host=$SECOND)",
                ResolutionProblem.ApiIncompatible(id = alpha, version = first, range = caret, api = second) to
                    "ApiIncompatible(id=$ALPHA, version=$FIRST, range=$caret, api=$SECOND)",
                ResolutionProblem.Missing(id = alpha, version = first, dependency = beta, range = caret) to
                    "Missing(id=$ALPHA, version=$FIRST, dependency=$BETA, range=$caret)",
                ResolutionProblem.Incompatible(id = alpha, version = first, dependency = beta, range = caret) to
                    "Incompatible(id=$ALPHA, version=$FIRST, dependency=$BETA, range=$caret)",
                ResolutionProblem.DependencyFailed(id = alpha, version = first, dependency = beta) to
                    "DependencyFailed(id=$ALPHA, version=$FIRST, dependency=$BETA)",
                ResolutionProblem.Cycle(id = alpha, version = first, cycle = listOf(alpha, beta)) to
                    "Cycle(id=$ALPHA, version=$FIRST, cycle=[$ALPHA, $BETA])",
            )
            shown.forEach { (problem, text) -> problem.toString() shouldBe text }
        }
    }

    context("an installed addon") {
        test("is equal by its id and version and shows both") {
            checkEquality(
                installedOf(id = ALPHA, version = FIRST),
                installedOf(id = ALPHA, version = FIRST),
                installedOf(id = BETA, version = FIRST),
                installedOf(id = ALPHA, version = SECOND),
            )
            installedOf(id = ALPHA, version = FIRST).toString() shouldBe "$ALPHA@$FIRST"
        }
    }
})
