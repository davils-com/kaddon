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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.archive.verification

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.krypt.x509.path.TrustAnchor

/**
 * The trust anchors of the application that the signers of an archive must lead to, asked for at every
 * verification, so the application can change them while it runs.
 *
 * @since 1.0.0
 */
public fun interface TrustAnchors {
    /**
     * Returns the anchors trusted now.
     *
     * @return the anchors; none means that no archive is trusted.
     * @since 1.0.0
     */
    public suspend fun anchors(): List<TrustAnchor>

    /**
     * Creating fixed anchors.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * Returns the fixed [anchors].
         *
         * @param anchors the anchors, copied.
         * @return the trust anchors.
         * @since 1.0.0
         */
        public fun of(anchors: List<TrustAnchor>): TrustAnchors {
            val copied = anchors.immutableList()
            return TrustAnchors { copied }
        }
    }
}
