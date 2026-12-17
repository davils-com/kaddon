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

import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.manifest.Limits
import com.davils.kaddon.manifest.fixture.ALPHA
import com.davils.kaddon.manifest.fixture.BETA
import com.davils.kaddon.manifest.fixture.DELTA
import com.davils.kaddon.manifest.fixture.GAMMA
import com.davils.kaddon.manifest.fixture.HOST
import com.davils.kaddon.manifest.fixture.candidateOf
import com.davils.kaddon.manifest.fixture.checkEquality
import com.davils.kaddon.manifest.fixture.idOf
import com.davils.kaddon.manifest.fixture.installedOf
import com.davils.kaddon.manifest.fixture.rangeOf
import com.davils.kaddon.manifest.fixture.resolutionOf
import com.davils.kaddon.manifest.fixture.resolutionOfAll
import com.davils.kaddon.manifest.fixture.selectedOf
import com.davils.kaddon.manifest.fixture.versionOf
import com.davils.kore.core.version.SemanticVersionRange
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val FIRST: String = "1.0.0"
private const val SECOND: String = "2.0.0"
private const val NEWER: String = "1.1.0"
private const val CARET_ONE: String = "^1.0"
private const val CARET_TWO: String = "^2.0"
private const val ALPHA_ONE: String = "$ALPHA@$FIRST"
private const val ALPHA_TWO: String = "$ALPHA@$SECOND"
private const val BETA_ONE: String = "$BETA@$FIRST"
private const val GAMMA_ONE: String = "$GAMMA@$FIRST"
private const val DELTA_ONE: String = "$DELTA@$FIRST"

class DefaultResolverTest : FunSpec({
    context("the version that is selected") {
        test("is the highest version of every addon") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = FIRST),
                candidateOf(id = ALPHA, version = SECOND),
                candidateOf(id = ALPHA, version = "2.0.0-rc.1"),
            )
            selectedOf(resolution) shouldBe listOf(ALPHA_TWO)
            resolution.isComplete shouldBe true
        }

        test("is the highest version that satisfies every range that requires it") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = FIRST),
                candidateOf(id = ALPHA, version = "1.4.0"),
                candidateOf(id = ALPHA, version = SECOND),
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA), rangeOf(CARET_ONE)) },
                candidateOf(id = GAMMA, version = FIRST) { requires(idOf(ALPHA), rangeOf("<1.4.0 || >=1.4.0 <1.5.0")) },
            )
            selectedOf(resolution) shouldBe listOf("$ALPHA@1.4.0", BETA_ONE, GAMMA_ONE)
            resolution.problems shouldBe emptyList()
        }

        test("is the highest one, and a dependent that excludes it falls back to an older version") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = FIRST),
                candidateOf(id = ALPHA, version = SECOND),
                candidateOf(id = BETA, version = NEWER) { requires(idOf(ALPHA), rangeOf(CARET_ONE)) },
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA)) },
                candidateOf(id = GAMMA, version = FIRST) { requires(idOf(ALPHA), rangeOf(CARET_TWO)) },
            )
            selectedOf(resolution) shouldBe listOf(ALPHA_TWO, BETA_ONE, GAMMA_ONE)
            resolution.problems shouldBe emptyList()
        }

        test("leaves out a dependent whose ranges conflict with every version") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = FIRST),
                candidateOf(id = ALPHA, version = SECOND),
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA), rangeOf(CARET_ONE)) },
                candidateOf(id = GAMMA, version = FIRST) { requires(idOf(ALPHA), rangeOf(CARET_TWO)) },
            )
            selectedOf(resolution) shouldBe listOf(ALPHA_TWO, GAMMA_ONE)
            resolution.problems shouldBe listOf(
                ResolutionProblem.Incompatible(
                    id = idOf(BETA),
                    version = versionOf(FIRST),
                    dependency = idOf(ALPHA),
                    range = rangeOf(CARET_ONE),
                ),
            )
            resolution.isComplete shouldBe false
        }
    }

    context("a dependency that cannot be met") {
        test("leaves out an addon that requires an addon nobody offers") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = FIRST),
                candidateOf(id = BETA, version = FIRST) { requires(idOf(DELTA), rangeOf(CARET_ONE)) },
            )
            selectedOf(resolution) shouldBe listOf(ALPHA_ONE)
            resolution.problems shouldBe listOf(
                ResolutionProblem.Missing(
                    id = idOf(BETA),
                    version = versionOf(FIRST),
                    dependency = idOf(DELTA),
                    range = rangeOf(CARET_ONE),
                ),
            )
        }

        test("cascades to every addon that requires the one left out") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = FIRST) { requires(idOf(DELTA)) },
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA)) },
                candidateOf(id = GAMMA, version = FIRST) {
                    requires(idOf(BETA))
                    optional(idOf(DELTA))
                },
            )
            selectedOf(resolution) shouldBe emptyList()
            resolution.problems shouldBe listOf(
                ResolutionProblem.Missing(
                    id = idOf(ALPHA),
                    version = versionOf(FIRST),
                    dependency = idOf(DELTA),
                    range = SemanticVersionRange.ANY,
                ),
                ResolutionProblem.DependencyFailed(
                    id = idOf(BETA),
                    version = versionOf(FIRST),
                    dependency = idOf(ALPHA),
                ),
                ResolutionProblem.DependencyFailed(
                    id = idOf(GAMMA),
                    version = versionOf(FIRST),
                    dependency = idOf(BETA),
                ),
            )
        }

        test("lets an optional dependency that is absent pass and holds one that is present to its range") {
            val absent = resolutionOf(
                candidateOf(id = BETA, version = FIRST) { optional(idOf(DELTA), rangeOf(CARET_ONE)) },
            )
            selectedOf(absent) shouldBe listOf(BETA_ONE)
            val outside = resolutionOf(
                candidateOf(id = ALPHA, version = SECOND),
                candidateOf(id = BETA, version = FIRST) { optional(idOf(ALPHA), rangeOf(CARET_ONE)) },
            )
            selectedOf(outside) shouldBe listOf(ALPHA_TWO)
            outside.problems shouldBe listOf(
                ResolutionProblem.Incompatible(
                    id = idOf(BETA),
                    version = versionOf(FIRST),
                    dependency = idOf(ALPHA),
                    range = rangeOf(CARET_ONE),
                ),
            )
        }
    }

    context("the installed addons") {
        test("satisfy a dependency within its range") {
            val resolution = resolutionOf(
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA), rangeOf(CARET_ONE)) },
                installed = listOf(installedOf(id = ALPHA, version = "1.2.0")),
            )
            selectedOf(resolution) shouldBe listOf(BETA_ONE)
        }

        test("refuse a dependent whose range excludes them") {
            val resolution = resolutionOf(
                candidateOf(id = BETA, version = NEWER) { requires(idOf(ALPHA), rangeOf(CARET_TWO)) },
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA), rangeOf(CARET_ONE)) },
                candidateOf(id = GAMMA, version = FIRST) { requires(idOf(ALPHA), rangeOf(CARET_TWO)) },
                installed = listOf(installedOf(id = ALPHA, version = "1.2.0")),
            )
            selectedOf(resolution) shouldBe listOf(BETA_ONE)
            resolution.problems shouldBe listOf(
                ResolutionProblem.Incompatible(
                    id = idOf(GAMMA),
                    version = versionOf(FIRST),
                    dependency = idOf(ALPHA),
                    range = rangeOf(CARET_TWO),
                ),
            )
        }

        test("refuse a candidate with an id that is installed already") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = SECOND),
                installed = listOf(installedOf(id = ALPHA, version = FIRST)),
            )
            selectedOf(resolution) shouldBe emptyList()
            resolution.problems shouldBe listOf(
                ResolutionProblem.Duplicate(id = idOf(ALPHA), version = versionOf(SECOND)),
            )
        }
    }

    context("a duplicate candidate") {
        test("is refused in every version of the same precedence and leaves the others") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = SECOND),
                candidateOf(id = ALPHA, version = "2.0.0+build.7"),
                candidateOf(id = ALPHA, version = FIRST),
            )
            selectedOf(resolution) shouldBe listOf(ALPHA_ONE)
            resolution.problems shouldBe listOf(
                ResolutionProblem.Duplicate(id = idOf(ALPHA), version = versionOf("2.0.0+build.7")),
            )
        }
    }

    context("the host and the API") {
        test("refuse a candidate whose host range excludes the host or that needs a host there is not") {
            val needy = candidateOf(id = ALPHA, version = FIRST) { host = rangeOf(CARET_TWO) }
            val older = candidateOf(id = BETA, version = FIRST) { host = rangeOf("^3.0") }
            val free = candidateOf(id = GAMMA, version = FIRST)
            val resolution = resolutionOf(needy, older, free)
            selectedOf(resolution) shouldBe listOf(ALPHA_ONE, GAMMA_ONE)
            resolution.problems shouldBe listOf(
                ResolutionProblem.HostIncompatible(
                    id = idOf(BETA),
                    version = versionOf(FIRST),
                    range = rangeOf("^3.0"),
                    host = HOST,
                ),
            )
            val hostless = resolutionOf(needy, free, host = null)
            selectedOf(hostless) shouldBe listOf(GAMMA_ONE)
            hostless.problems shouldBe listOf(
                ResolutionProblem.HostIncompatible(
                    id = idOf(ALPHA),
                    version = versionOf(FIRST),
                    range = rangeOf(CARET_TWO),
                    host = null,
                ),
            )
        }

        test("refuse a candidate whose API range excludes the API of the host") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = SECOND) { api = rangeOf(CARET_TWO) },
                candidateOf(id = ALPHA, version = FIRST),
            )
            selectedOf(resolution) shouldBe listOf(ALPHA_ONE)
            val later = resolutionOf(
                candidateOf(id = ALPHA, version = SECOND) { api = rangeOf(CARET_TWO) },
                api = versionOf("2.3.0"),
            )
            selectedOf(later) shouldBe listOf(ALPHA_TWO)
            resolution.problems shouldBe emptyList()
        }

        test("report the incompatible version of an addon that is left out entirely") {
            val resolution = resolutionOf(candidateOf(id = ALPHA, version = SECOND) { api = rangeOf(CARET_TWO) })
            resolution.problems shouldBe listOf(
                ResolutionProblem.ApiIncompatible(
                    id = idOf(ALPHA),
                    version = versionOf(SECOND),
                    range = rangeOf(CARET_TWO),
                    api = versionOf(FIRST),
                ),
            )
        }
    }

    context("a cycle") {
        test("leaves out the addons in it and those that require them") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = FIRST) { requires(idOf(BETA)) },
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA)) },
                candidateOf(id = GAMMA, version = FIRST) { requires(idOf(ALPHA)) },
                candidateOf(id = DELTA, version = FIRST),
            )
            selectedOf(resolution) shouldBe listOf(DELTA_ONE)
            val cycle = listOf(idOf(ALPHA), idOf(BETA))
            resolution.problems shouldBe listOf(
                ResolutionProblem.Cycle(id = idOf(ALPHA), version = versionOf(FIRST), cycle = cycle),
                ResolutionProblem.Cycle(id = idOf(BETA), version = versionOf(FIRST), cycle = cycle),
                ResolutionProblem.DependencyFailed(
                    id = idOf(GAMMA),
                    version = versionOf(FIRST),
                    dependency = idOf(ALPHA),
                ),
            )
        }

        test("is broken by an older version outside it") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = SECOND) { requires(idOf(BETA)) },
                candidateOf(id = ALPHA, version = FIRST),
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA)) },
            )
            selectedOf(resolution) shouldBe listOf(ALPHA_ONE, BETA_ONE)
            resolution.problems shouldBe emptyList()
        }

        test("is never closed by an optional dependency") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = FIRST) { optional(idOf(BETA)) },
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA)) },
            )
            selectedOf(resolution) shouldBe listOf(ALPHA_ONE, BETA_ONE)
        }
    }

    context("the order of the selection") {
        test("places every addon after those it requires and the smallest ready id first") {
            val resolution = resolutionOf(
                candidateOf(id = DELTA, version = FIRST),
                candidateOf(id = GAMMA, version = FIRST) { requires(idOf(BETA)) },
                candidateOf(id = BETA, version = FIRST) { requires(idOf(DELTA)) },
                candidateOf(id = ALPHA, version = FIRST) { optional(idOf(GAMMA)) },
            )
            selectedOf(resolution) shouldBe listOf(ALPHA_ONE, DELTA_ONE, BETA_ONE, GAMMA_ONE)
        }

        test("depends on the content of the candidates only, never on their order") {
            val candidates = listOf(
                candidateOf(id = ALPHA, version = FIRST),
                candidateOf(id = ALPHA, version = SECOND),
                candidateOf(id = BETA, version = FIRST) { requires(idOf(ALPHA), rangeOf(CARET_ONE)) },
                candidateOf(id = GAMMA, version = FIRST) { requires(idOf(ALPHA), rangeOf(CARET_TWO)) },
                candidateOf(id = GAMMA, version = NEWER) { requires(idOf(DELTA)) },
                candidateOf(id = DELTA, version = FIRST) { host = rangeOf("^9.0") },
            )
            val expected = resolutionOfAll(candidates)
            candidates.indices.forEach { shift ->
                val rotated = candidates.drop(shift) + candidates.take(shift)
                resolutionOfAll(rotated) shouldBe expected
                resolutionOfAll(rotated.asReversed()) shouldBe expected
            }
        }
    }

    context("the limits of the resolver") {
        test("refuse more candidates or installed addons than a host may hold") {
            val many = (0..Limits.MAX_CANDIDATES).map { index -> candidateOf(id = "acme.a$index", version = FIRST) }
            val refused = resolutionOfAll(many)
            refused.selected shouldBe emptyList()
            val tooMany = ResolutionProblem.TooMany(count = many.size, limit = Limits.MAX_CANDIDATES)
            refused.problems shouldBe listOf(tooMany)
            val installed = many.map { manifest -> InstalledAddon(manifest.id, manifest.version) }
            resolutionOf(installed = installed).problems.size shouldBe 1
            val most = resolutionOfAll(many.drop(1))
            most.selected.size shouldBe Limits.MAX_CANDIDATES
        }
    }

    context("the resolution") {
        test("reports the capabilities of the addons it selects") {
            val resolution = resolutionOf(
                candidateOf(id = ALPHA, version = FIRST) { uses(Capability("storage.read")) },
                candidateOf(id = BETA, version = FIRST),
            )
            resolution.capabilities shouldBe mapOf(idOf(ALPHA) to setOf(Capability("storage.read")))
        }

        test("is equal by its selection and its problems and shows the selection") {
            val alpha = candidateOf(id = ALPHA, version = FIRST)
            val broken = candidateOf(id = BETA, version = FIRST) { requires(idOf(DELTA)) }
            val resolution = resolutionOf(alpha, broken)
            checkEquality(
                resolution,
                resolutionOf(alpha, broken),
                resolutionOf(alpha),
                resolutionOf(candidateOf(id = ALPHA, version = SECOND), broken),
            )
            resolution.toString() shouldBe "Resolution(selected=[AddonManifest($ALPHA@$FIRST)], problems=1)"
            DefaultResolver().toString() shouldBe "DefaultResolver"
        }
    }
})
