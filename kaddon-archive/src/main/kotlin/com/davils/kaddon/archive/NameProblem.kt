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

package com.davils.kaddon.archive

/**
 * Why the name of an entry was refused. A name is a relative path of segments separated by `/`, with a trailing `/`
 * for a directory.
 *
 * @since 1.0.0
 */
public enum class NameProblem {
    /**
     * The name is empty.
     *
     * @since 1.0.0
     */
    Empty,

    /**
     * The name starts with `/`.
     *
     * @since 1.0.0
     */
    Absolute,

    /**
     * The name holds a `\`, which some readers take for a separator.
     *
     * @since 1.0.0
     */
    Backslash,

    /**
     * A segment of the name is `.` or `..`.
     *
     * @since 1.0.0
     */
    DotSegment,

    /**
     * A segment of the name is empty, such as in `com//Billing.class`.
     *
     * @since 1.0.0
     */
    EmptySegment,

    /**
     * The name holds a character that is not shown as it is: a control, format or separator character other than a
     * space, a bidirectional override, a private use or unassigned code point or a lone surrogate.
     *
     * @since 1.0.0
     */
    UnsafeCharacter,
}
