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

package com.davils.kaddon.core.addon

import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Where an addon comes from, such as the code of the application or an archive loaded into a class space of its
 * own, and what the host must do for its code to run there and to give it back.
 *
 * The host adds [context] to the scope of the addon and runs every suspending callback of the addon, its start, the
 * work after the start, its stop, its health check, its interceptors and its handlers of events, in it when it is not
 * empty; it runs the setup of the addon, which does not suspend, through [enter]. A loader uses both to set the
 * context class loader of a thread to the class space of the archive.
 *
 * A host owns an origin from the moment it is built with it or the origin is handed to the load of an addon, and
 * calls [release] exactly once, after the addon was withdrawn completely: when it was unloaded, when its load or its
 * start failed, and when the host shut down.
 *
 * Implementations are thread-safe.
 *
 * @since 1.0.0
 */
public interface AddonOrigin {
    /**
     * A short description that is no secret, such as `code` or the digest of an archive; it is shown escaped and
     * shortened.
     *
     * @since 1.0.0
     */
    public val description: String

    /**
     * The context every coroutine and every suspending callback of the addon runs in; empty by default.
     *
     * @since 1.0.0
     */
    public val context: CoroutineContext get() = EmptyCoroutineContext

    /**
     * Runs [block], code of the addon that does not suspend, within the origin; by default it only runs it.
     *
     * @param T the result of [block].
     * @param block the code of the addon.
     * @return what [block] returns.
     * @since 1.0.0
     */
    public fun <T> enter(block: () -> T): T = block()

    /**
     * Gives back what the origin holds, such as a class space. The host calls it once, contained and within the stop
     * timeout of the host; a failure is reported but changes nothing.
     *
     * @since 1.0.0
     */
    public suspend fun release()

    /**
     * The origin of an addon that is part of the code of the application, which holds nothing to give back.
     *
     * @since 1.0.0
     */
    public object Code : AddonOrigin {
        /**
         * Always `code`.
         *
         * @since 1.0.0
         */
        override val description: String = "code"

        /**
         * Does nothing.
         *
         * @since 1.0.0
         */
        override suspend fun release(): Unit = Unit

        /**
         * Shows the origin.
         *
         * @return `Code`.
         * @since 1.0.0
         */
        override fun toString(): String = "Code"
    }
}
