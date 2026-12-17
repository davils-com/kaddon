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

package com.davils.kaddon.loader.visibility

/**
 * Decides what a class space sees. Kaddon creates the policy of every class space from the [Visibility] of its loader
 * and the manifests of the addon and its dependencies; it routes, in this order:
 *
 * 1. a package of a module of the JDK to [Route.Platform] if the module exports it to everyone and neither the package
 *    nor the module is denied by [PlatformAccess], and to [Route.Denied] otherwise;
 * 2. a package the [SharedPackages] share to [Route.Host], and a package under a shared package that they do not share,
 *    because a segment below it is named `internal`, to [Route.Denied];
 * 3. a package a dependency of the addon exports and defines to [Route.Dependency];
 * 4. a package under `java`, `javax` or `kotlin` to [Route.Denied];
 * 5. a package of the archive to [Route.Own];
 * 6. everything else, and every name that is no binary name of at most
 *    [com.davils.kaddon.loader.Limits.MAX_NAME_LENGTH] characters, to [Route.Denied].
 *
 * A class space is not a sandbox: the policy decides which classes an addon can name and link against, but code in
 * the same JVM can still use reflection, threads, memory and native access as the JVM allows. Code that cannot be
 * trusted runs in a process of its own.
 *
 * Implementations are immutable and thread-safe.
 *
 * @since 1.0.0
 */
public interface VisibilityPolicy {
    /**
     * Routes the class [className].
     *
     * @param className the binary name of the class, such as `com.acme.billing.Billing$Invoice`.
     * @return where the class comes from.
     * @since 1.0.0
     */
    public fun route(className: String): Route

    /**
     * Routes the resource [name] by its package, as [route] routes a class of that package. A resource whose
     * directories are no package, such as one under `META-INF`, only its own archive serves.
     *
     * @param name the name of the resource, such as `com/acme/billing/rates.json`.
     * @return where the resource comes from.
     * @since 1.0.0
     */
    public fun routeResource(name: String): Route
}
