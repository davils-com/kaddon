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
        description = "The server of Kaddon, the addon system of Davils, for addons in a process of their own, on " +
            "the JVM: the client started through Knot with a one-time token, the connection over Konnect that only " +
            "the current user reaches, a proxy addon in the host, heartbeats, restarts with a backoff of kontinuity " +
            "and the end of the whole process tree."
    }
}

dependencies {
    api(project(":kaddon-remote"))
    api(project(":kaddon-archive"))
    api(libs.knot.process)
    api(libs.konnect.ipc.server)
    implementation(project(":kaddon-process:kaddon-process-client"))
    implementation(libs.kontinuity.retry)
}

val testConfigurations: Set<String> = setOf("unitTestImplementation", "integrationTestImplementation")

configurations.matching { configuration -> configuration.name in testConfigurations }.configureEach {
    dependencies.add(project.dependencies.project(":kaddon-testing"))
}
