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

package com.davils.kaddon.core.pipeline

/**
 * What an execution does when an interceptor fails. A cancellation always ends the execution and reaches its caller.
 *
 * @since 1.0.0
 */
public enum class FailurePolicy {
    /**
     * The execution stops and returns [PipelineResult.Failed]; interceptors waiting in [PipelineCall.proceed] resume.
     *
     * @since 1.0.0
     */
    Propagate,

    /**
     * The failed interceptor is skipped and the execution continues with the next one.
     *
     * @since 1.0.0
     */
    Isolate,
}
