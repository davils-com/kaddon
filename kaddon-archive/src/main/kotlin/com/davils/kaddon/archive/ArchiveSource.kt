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

import com.davils.kore.core.outcome.Outcome
import kotlinx.io.bytestring.ByteString

/**
 * Where the bytes of an addon archive come from: the only way an archive reaches Kaddon, which never opens a file.
 * The application implements it and decides where the bytes come from, such as a database, a download or a file it
 * reads itself.
 *
 * The bytes a source hands out may come from an attacker; [ArchiveReader.read] checks their size against its limit
 * again and contains a source that throws.
 *
 * @since 1.0.0
 */
public fun interface ArchiveSource {
    /**
     * Reads the whole archive.
     *
     * @param limit the most bytes the reader accepts; a source should stop reading beyond it and return
     *   [SourceFailure.TooLarge].
     * @return the bytes of the archive, or why there are none.
     * @since 1.0.0
     */
    public suspend fun read(limit: Int): Outcome<ByteString, SourceFailure>

    /**
     * Creating sources.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * Returns a source of [bytes] that the application holds already.
         *
         * @param bytes the bytes of the archive.
         * @return the source, which refuses [bytes] with [SourceFailure.TooLarge] if they exceed the limit.
         * @since 1.0.0
         */
        public fun of(bytes: ByteString): ArchiveSource = ArchiveSource { limit -> bounded(bytes, limit) }

        private fun bounded(bytes: ByteString, limit: Int): Outcome<ByteString, SourceFailure> {
            if (bytes.size > limit) return Outcome.Failure(SourceFailure.TooLarge)
            return Outcome.Success(bytes)
        }
    }
}
