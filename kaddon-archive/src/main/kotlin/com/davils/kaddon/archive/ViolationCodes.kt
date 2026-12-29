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

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The stable codes of the violations the description of an [ArchiveReader] reports. Their values never change once
 * released.
 *
 * @since 1.0.0
 */
public object ViolationCodes {
    /**
     * A limit does not lie between 1 and its maximum in [Limits].
     *
     * @since 1.0.0
     */
    public val INVALID_LIMIT: ViolationCode = ViolationCode("kaddon.archive.invalid-limit")

    /**
     * [ArchiveReaderBuilder.manifest] is no name an entry of an archive can have, names a nested archive or
     * names a file that no signature covers.
     *
     * @since 1.2.0
     */
    public val INVALID_MANIFEST: ViolationCode = ViolationCode("kaddon.archive.invalid-manifest")
}
