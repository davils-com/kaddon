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
    id("org.jetbrains.kotlin.multiplatform")
    id("kaddon.base")
    id("kaddon.dependency-locking")
    id("kaddon.git-hooks")
    id("kaddon.trivy")
    id("kaddon.assurance")
    id("kaddon.platform")
    id("kaddon.web-tools")
    id("kaddon.testing")
    id("kaddon.detekt")
    id("kaddon.coverage")
    id("kaddon.api-validation")
    id("kaddon.docs")
    id("kaddon.publish")
    id("kaddon.archives")
    id("kaddon.tool-classpaths")
}

kreate {
    assurance {
        advisories {
            configurations = setOf(
                "jvmCompileClasspath",
                "jvmRuntimeClasspath",
                "jvmUnitTestCompileClasspath",
                "jvmUnitTestRuntimeClasspath",
                "jvmIntegrationTestCompileClasspath",
                "jvmIntegrationTestRuntimeClasspath",
                "wasmJsCompileClasspath",
                "wasmJsRuntimeClasspath",
                "wasmJsTestCompileClasspath",
                "wasmJsTestRuntimeClasspath",
                "linuxX64CompileKlibraries",
                "linuxX64TestCompileKlibraries",
                "macosArm64CompileKlibraries",
                "macosArm64TestCompileKlibraries",
                "mingwX64CompileKlibraries",
                "mingwX64TestCompileKlibraries",
            )
        }
    }
}
