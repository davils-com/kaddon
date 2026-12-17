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

package com.davils.kaddon.manifest.codec

/**
 * Why the structure of an encoded manifest was refused.
 *
 * @since 1.0.0
 */
public enum class MalformedReason {
    /**
     * The bytes are no JSON text of RFC 8259 in its strict form: UTF-8 without a byte order mark, unique member
     * names, integers only and nothing after the value.
     *
     * @since 1.0.0
     */
    Syntax,

    /**
     * The JSON nests deeper than [com.davils.kaddon.manifest.Limits.MAX_DEPTH], holds more than
     * [com.davils.kaddon.manifest.Limits.MAX_ENTRIES] elements in an array or members in an object, or a text longer
     * than [com.davils.kaddon.manifest.Limits.MAX_STRING_LENGTH].
     *
     * @since 1.0.0
     */
    OverLimit,

    /**
     * An object has a member that the schema does not know.
     *
     * @since 1.0.0
     */
    UnknownMember,

    /**
     * An object lacks a member that the schema requires.
     *
     * @since 1.0.0
     */
    MissingMember,

    /**
     * A value has another type than the schema gives it, such as a number where a text belongs, or `null`.
     *
     * @since 1.0.0
     */
    WrongType,
}
