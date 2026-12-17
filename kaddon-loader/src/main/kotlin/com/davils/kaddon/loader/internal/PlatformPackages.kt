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

package com.davils.kaddon.loader.internal

import com.davils.kaddon.loader.visibility.PlatformAccess
import com.davils.kaddon.loader.visibility.Route

internal class PlatformPackages(private val access: PlatformAccess) {
    private val modules: Map<String, Module> = platformModules()

    fun isPlatform(packageName: String): Boolean = packageName in modules

    fun routeOf(packageName: String): Route? {
        val module = modules[packageName] ?: return null
        val isVisible = module.isExported(packageName) && !access.isDenied(packageName, module.name)
        return Route.Platform.takeIf { isVisible } ?: Route.Denied
    }

    private companion object {
        private fun platformModules(): Map<String, Module> {
            val platform = ClassLoader.getPlatformClassLoader()
            val layer = ModuleLayer.boot()
            val modules = layer.modules().filter { module ->
                val loader = module.classLoader
                loader == null || loader == platform
            }
            return modules.flatMap { module -> module.packages.map { name -> name to module } }.toMap()
        }
    }
}
