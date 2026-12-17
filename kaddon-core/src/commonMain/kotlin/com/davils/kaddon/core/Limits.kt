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

package com.davils.kaddon.core

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * The hard limits of a host, checked before any work that grows with them. The limits a host describes with
 * [HostBuilder.limits] lie between 1 and these maxima.
 *
 * @since 1.0.0
 */
public object Limits {
    /**
     * The longest id of an addon, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_ID_LENGTH: Int = 128

    /**
     * The longest name of a host, of a pipeline, of a phase, of an extension point, of a capability and of a service,
     * in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_NAME_LENGTH: Int = 63

    /**
     * The most addons one host holds at a time.
     *
     * @since 1.0.0
     */
    public const val MAX_ADDONS: Int = 1_024

    /**
     * The most interceptors one pipeline runs.
     *
     * @since 1.0.0
     */
    public const val MAX_INTERCEPTORS: Int = 512

    /**
     * The most extensions one extension point holds.
     *
     * @since 1.0.0
     */
    public const val MAX_EXTENSIONS: Int = 4_096

    /**
     * The most phases of one pipeline.
     *
     * @since 1.0.0
     */
    public const val MAX_PHASES: Int = 32

    /**
     * The deepest nesting of executions of pipelines, such as an interceptor that executes a pipeline itself.
     *
     * @since 1.0.0
     */
    public const val MAX_PIPELINE_DEPTH: Int = 32

    /**
     * The most declarations one setup records: dependencies, extension points, extensions, pipelines, interceptors,
     * subscriptions, capabilities, health checks, shutdown tasks, starts and stops together.
     *
     * @since 1.0.0
     */
    public const val MAX_DECLARATIONS: Int = 4_096

    /**
     * The longest key of an extension, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_KEY_LENGTH: Int = 256

    /**
     * The most services one host offers.
     *
     * @since 1.0.0
     */
    public const val MAX_SERVICES: Int = 256

    /**
     * The most grants one [com.davils.kaddon.core.service.GrantPolicy] built with
     * [com.davils.kaddon.core.service.GrantPolicy.of] holds.
     *
     * @since 1.0.0
     */
    public const val MAX_GRANTS: Int = 4_096

    /**
     * The longest timeout of a host.
     *
     * @since 1.0.0
     */
    public val MAX_TIMEOUT: Duration = 10.minutes
}
