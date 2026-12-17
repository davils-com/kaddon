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
        description = "The client of Kaddon, the addon system of Davils, for the JVM: the program of an addon " +
            "process that connects to its server over Konnect, proves its one-time token, verifies and loads the one " +
            "archive it is sent into a host of its own and serves the channels and notifications its addon offers."
    }
}

dependencies {
    api(project(":kaddon-remote"))
    api(project(":kaddon-loader"))
    api(libs.konnect.ipc.client)
}

configurations.matching { configuration -> configuration.name == "unitTestImplementation" }.configureEach {
    dependencies.add(project.dependencies.project(":kaddon-testing"))
    dependencies.add(project.dependencies.create(libs.konnect.ipc.server.get()))
}
