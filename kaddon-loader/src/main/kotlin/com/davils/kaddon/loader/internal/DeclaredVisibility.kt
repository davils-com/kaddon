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

import com.davils.kaddon.loader.PackageConflict
import com.davils.kaddon.loader.space.ClassSpace
import com.davils.kaddon.loader.visibility.Route
import com.davils.kaddon.loader.visibility.SharedPackages
import com.davils.kaddon.loader.visibility.VisibilityPolicy

internal class DeclaredVisibility(
    private val platform: PlatformPackages,
    private val shared: SharedPackages,
    private val imports: Map<String, ClassSpace>,
    private val own: Set<String>,
) : VisibilityPolicy {
    private val conflicts: List<Pair<PackageConflict, (String) -> Boolean>> = listOf(
        PackageConflict.Platform to platform::isPlatform,
        PackageConflict.Shared to shared::covers,
        PackageConflict.Dependency to { name -> name in imports },
        PackageConflict.Reserved to ::isReserved,
    )

    override fun route(className: String): Route {
        if (!isBinaryName(className)) return Route.Denied
        return routeOf(packageOf(className))
    }

    override fun routeResource(name: String): Route {
        val packageName = resourcePackageOf(name) ?: return Route.Own
        return routeOf(packageName)
    }

    fun conflictOf(packageName: String): PackageConflict? {
        val conflict = conflicts.firstOrNull { (_, isConflicting) -> isConflicting(packageName) }
        return conflict?.first
    }

    override fun toString(): String = "DeclaredVisibility(imports=${imports.size}, own=${own.size})"

    private fun routeOf(packageName: String): Route {
        val shared = platform.routeOf(packageName) ?: hostRouteOf(packageName)
        return shared ?: dependencyRouteOf(packageName) ?: ownRouteOf(packageName)
    }

    private fun hostRouteOf(packageName: String): Route? {
        if (packageName in shared) return Route.Host
        return Route.Denied.takeIf { shared.covers(packageName) }
    }

    private fun dependencyRouteOf(packageName: String): Route? {
        val space = imports[packageName] ?: return null
        return Route.Dependency(space)
    }

    private fun ownRouteOf(packageName: String): Route {
        val isOwn = !isReserved(packageName) && packageName in own
        return Route.Own.takeIf { isOwn } ?: Route.Denied
    }
}
