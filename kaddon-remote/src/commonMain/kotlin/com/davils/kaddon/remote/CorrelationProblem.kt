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

package com.davils.kaddon.remote

/**
 * Why a reply was not taken as the answer of a call or a health check.
 *
 * @since 1.0.0
 */
public enum class CorrelationProblem {
    /**
     * The id was never given to a call or a health check of this side.
     *
     * @since 1.0.0
     */
    Unknown,

    /**
     * The call or health check of the id was already answered.
     *
     * @since 1.0.0
     */
    Duplicate,

    /**
     * The call or health check of the id was given up, after its timeout or when its caller was cancelled.
     *
     * @since 1.0.0
     */
    Late,
}
