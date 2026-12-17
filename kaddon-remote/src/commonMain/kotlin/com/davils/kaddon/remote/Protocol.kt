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
 * The version of the protocol between a server and an addon process.
 *
 * Both sides speak exactly one version. A server refuses an addon process whose `Hello` names another version, and an
 * addon process refuses a server whose `Ready` names another version; neither side falls back to an older version.
 *
 * @since 1.0.0
 */
public object Protocol {
    /**
     * The version this library speaks.
     *
     * @since 1.0.0
     */
    public const val VERSION: Int = 1
}
