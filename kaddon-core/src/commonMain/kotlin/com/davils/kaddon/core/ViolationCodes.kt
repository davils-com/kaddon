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

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The stable codes of the violations the description of a host and the load of an addon report. Their values never
 * change once released.
 *
 * @since 1.0.0
 */
public object ViolationCodes {
    /**
     * The name of the host is not a lower-case label of at most [Limits.MAX_NAME_LENGTH] characters.
     *
     * @since 1.0.0
     */
    public val INVALID_NAME: ViolationCode = ViolationCode("kaddon.core.invalid-name")

    /**
     * The host declares no identity.
     *
     * @since 1.0.0
     */
    public val MISSING_IDENTITY: ViolationCode = ViolationCode("kaddon.core.missing-identity")

    /**
     * The identity of the host declares no version.
     *
     * @since 1.0.0
     */
    public val MISSING_VERSION: ViolationCode = ViolationCode("kaddon.core.missing-version")

    /**
     * A timeout is not positive or longer than [Limits.MAX_TIMEOUT].
     *
     * @since 1.0.0
     */
    public val INVALID_TIMEOUT: ViolationCode = ViolationCode("kaddon.core.invalid-timeout")

    /**
     * A limit of the host is below 1 or above its hard maximum in [Limits].
     *
     * @since 1.0.0
     */
    public val INVALID_LIMIT: ViolationCode = ViolationCode("kaddon.core.invalid-limit")

    /**
     * The host installs more addons than its limit.
     *
     * @since 1.0.0
     */
    public val TOO_MANY_ADDONS: ViolationCode = ViolationCode("kaddon.core.too-many-addons")

    /**
     * An addon is installed more than once, or another addon has its id.
     *
     * @since 1.0.0
     */
    public val DUPLICATE_ADDON: ViolationCode = ViolationCode("kaddon.core.duplicate-addon")

    /**
     * An addon requires an addon that is not installed.
     *
     * @since 1.0.0
     */
    public val MISSING_ADDON: ViolationCode = ViolationCode("kaddon.core.missing-addon")

    /**
     * Addons require each other in a cycle.
     *
     * @since 1.0.0
     */
    public val ADDON_CYCLE: ViolationCode = ViolationCode("kaddon.core.addon-cycle")

    /**
     * The setup of an addon failed, reached another addon or declares no start or more than one.
     *
     * @since 1.0.0
     */
    public val INVALID_SETUP: ViolationCode = ViolationCode("kaddon.core.invalid-setup")

    /**
     * The setup of an addon records more than [Limits.MAX_DECLARATIONS] declarations.
     *
     * @since 1.0.0
     */
    public val TOO_MANY_DECLARATIONS: ViolationCode = ViolationCode("kaddon.core.too-many-declarations")

    /**
     * Two addons declare an extension point of the same name, or one addon declares it twice.
     *
     * @since 1.0.0
     */
    public val DUPLICATE_POINT: ViolationCode = ViolationCode("kaddon.core.duplicate-point")

    /**
     * An addon extends a point that no addon of the host declares.
     *
     * @since 1.0.0
     */
    public val UNKNOWN_POINT: ViolationCode = ViolationCode("kaddon.core.unknown-point")

    /**
     * An addon extends a point of the same name but of another type.
     *
     * @since 1.0.0
     */
    public val WRONG_EXTENSION_TYPE: ViolationCode = ViolationCode("kaddon.core.wrong-extension-type")

    /**
     * An addon extends a point of [com.davils.kaddon.core.extension.Cardinality.Single] that already holds an
     * extension.
     *
     * @since 1.0.0
     */
    public val SINGLE_TAKEN: ViolationCode = ViolationCode("kaddon.core.single-taken")

    /**
     * An extension has the key of another extension of the same point.
     *
     * @since 1.0.0
     */
    public val DUPLICATE_KEY: ViolationCode = ViolationCode("kaddon.core.duplicate-key")

    /**
     * A point would hold more extensions than the limit of the host.
     *
     * @since 1.0.0
     */
    public val TOO_MANY_EXTENSIONS: ViolationCode = ViolationCode("kaddon.core.too-many-extensions")

    /**
     * Two addons declare a pipeline of the same name, or one addon declares it twice.
     *
     * @since 1.0.0
     */
    public val DUPLICATE_PIPELINE: ViolationCode = ViolationCode("kaddon.core.duplicate-pipeline")

    /**
     * An addon intercepts a pipeline that no addon of the host declares.
     *
     * @since 1.0.0
     */
    public val UNKNOWN_PIPELINE: ViolationCode = ViolationCode("kaddon.core.unknown-pipeline")

    /**
     * An addon intercepts a pipeline of the same name but with other types or without the phase.
     *
     * @since 1.0.0
     */
    public val WRONG_PIPELINE_TYPE: ViolationCode = ViolationCode("kaddon.core.wrong-pipeline-type")

    /**
     * A pipeline would run more interceptors than the limit of the host.
     *
     * @since 1.0.0
     */
    public val TOO_MANY_INTERCEPTORS: ViolationCode = ViolationCode("kaddon.core.too-many-interceptors")

    /**
     * A pipeline declares no phase, a phase twice or more than [Limits.MAX_PHASES] phases.
     *
     * @since 1.0.0
     */
    public val INVALID_PHASES: ViolationCode = ViolationCode("kaddon.core.invalid-phases")

    /**
     * The host offers two services of the same name.
     *
     * @since 1.0.0
     */
    public val DUPLICATE_SERVICE: ViolationCode = ViolationCode("kaddon.core.duplicate-service")

    /**
     * The host offers more than [Limits.MAX_SERVICES] services.
     *
     * @since 1.0.0
     */
    public val TOO_MANY_SERVICES: ViolationCode = ViolationCode("kaddon.core.too-many-services")

    /**
     * The reason of [com.davils.kaddon.core.addon.AddonContext.conclude] is not a code of lower-case labels separated
     * by dots of at most [Limits.MAX_NAME_LENGTH] characters, such as `instance.handoff`.
     *
     * @since 1.1.0
     */
    public val INVALID_REASON: ViolationCode = ViolationCode("kaddon.core.invalid-reason")

    /**
     * An addon called [com.davils.kaddon.core.addon.AddonContext.conclude] outside its start while the host starts:
     * after its start ended, from the work after the start, a stop, a health check or a listener, while it is loaded
     * into a running host, or on a context the host did not create.
     *
     * @since 1.1.0
     */
    public val CONCLUDE_OUTSIDE_START: ViolationCode = ViolationCode("kaddon.core.conclude-outside-start")

    /**
     * An addon called [com.davils.kaddon.core.addon.AddonContext.conclude] after it had concluded the start of the
     * host already.
     *
     * @since 1.1.0
     */
    public val ALREADY_CONCLUDED: ViolationCode = ViolationCode("kaddon.core.already-concluded")
}
