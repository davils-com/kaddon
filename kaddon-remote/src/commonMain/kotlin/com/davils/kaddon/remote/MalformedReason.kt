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
 * Why the body of a frame was refused as a message.
 *
 * @since 1.0.0
 */
public enum class MalformedReason {
    /**
     * The body ends inside a data item of CBOR, or is empty.
     *
     * @since 1.0.0
     */
    Truncated,

    /**
     * The body is no well-formed CBOR of RFC 8949, or bytes follow its data item.
     *
     * @since 1.0.0
     */
    Syntax,

    /**
     * A text string is not valid UTF-8.
     *
     * @since 1.0.0
     */
    InvalidText,

    /**
     * The body is well formed but not in the deterministic encoding of RFC 8949 section 4.2.1, such as an argument
     * longer than it needs to be or map keys out of order.
     *
     * @since 1.0.0
     */
    NotDeterministic,

    /**
     * The body holds a string, array or map of indefinite length.
     *
     * @since 1.0.0
     */
    IndefiniteLength,

    /**
     * A map holds a key twice.
     *
     * @since 1.0.0
     */
    DuplicateKey,

    /**
     * The body, a string, a map or a field is larger than its limit in [Limits].
     *
     * @since 1.0.0
     */
    OverLimit,

    /**
     * The message names a type the protocol does not know.
     *
     * @since 1.0.0
     */
    UnknownType,

    /**
     * The message has a key its type does not know.
     *
     * @since 1.0.0
     */
    UnknownKey,

    /**
     * The message lacks a key its type requires.
     *
     * @since 1.0.0
     */
    MissingKey,

    /**
     * A value has another type of CBOR than its key requires, such as a text where an unsigned integer belongs, or
     * the body is no map.
     *
     * @since 1.0.0
     */
    WrongType,

    /**
     * A value has the right type but is no valid value of its key, such as a channel name that breaks its rule, an
     * id of zero or a code the protocol does not know.
     *
     * @since 1.0.0
     */
    InvalidValue,
}
