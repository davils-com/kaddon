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

import com.davils.kreate.platform.NativeTarget
import com.davils.kreate.platform.WebEnvironment
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.TestExecutable
import org.jetbrains.kotlin.konan.target.KonanTarget

plugins {
    id("kaddon.base")
}

val windowsTestStack: String = "-Wl,--stack,${8 * 1024 * 1024}"

val kaddonModuleName: String = "com.davils.kaddon.${name.removePrefix("kaddon-").replace("-", ".")}"

kreate {
    platform {
        javaVersion = JavaVersion.VERSION_25
        explicitApi = true
        allWarningsAsErrors = true

        compiler {
            progressiveMode = true
            extraWarnings = true
            languageVersion = KotlinVersion.KOTLIN_2_5
            apiVersion = KotlinVersion.KOTLIN_2_4
            jvmDefault = JvmDefaultMode.NO_COMPATIBILITY
        }

        jvm {
            moduleName = kaddonModuleName
            javaWarningsAsErrors = true
        }
    }
}

pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
    kreate {
        platform {
            multiplatform {
                targets {
                    jvm = true
                    wasmJs = setOf(WebEnvironment.NODE)
                    native = setOf(NativeTarget.LINUX_X64, NativeTarget.MACOS_ARM64, NativeTarget.MINGW_X64)
                }
            }
        }
    }
}

plugins.withId("org.jetbrains.kotlin.multiplatform") {
    extensions.configure<KotlinMultiplatformExtension> {
        targets.withType<KotlinNativeTarget>().configureEach {
            if (konanTarget != KonanTarget.MINGW_X64) return@configureEach
            binaries.withType<TestExecutable>().configureEach { linkerOpts(windowsTestStack) }
        }
    }
}
