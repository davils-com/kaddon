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

import java.time.Duration

plugins {
    id("kaddon.base")
}

kreate {
    assurance {
        standards {
            enabled = true
            reviewEvery = Duration.ofDays(365)

            inventory {
                includes.set(setOf("*.md", "kaddon-*/src/**"))
            }

            unicode {
                note = "Addon ids, names of pipelines, phases and extension points and every failure text are shown " +
                    "through SafeText."
            }

            rfc(8259) {
                note = "JSON: the manifest of an addon, read with the strict parser of krypt-jose and written as " +
                    "canonical JSON by kaddon-manifest."
            }
        }
    }
}
