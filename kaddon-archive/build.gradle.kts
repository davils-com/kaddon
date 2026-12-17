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

plugins {
    id("kaddon.jvm-library")
}

kreate {
    project {
        description = "Addon archives of Kaddon, the addon system of Davils, for the JVM: read in memory within " +
            "limits, digested and verified against the trust anchors and the revocation checks of the application."
    }
}

dependencies {
    api(project(":kaddon-manifest"))
    api(libs.krypt.x509)
    api(libs.krypt.cms)
    api(libs.konfetti.core)
    api(libs.kore.kheck)
    api(libs.kotlinx.io.bytestring)

}

configurations.matching { configuration -> configuration.name == "unitTestImplementation" }.configureEach {
    dependencies.add(project.dependencies.project(":kaddon-testing"))
}
