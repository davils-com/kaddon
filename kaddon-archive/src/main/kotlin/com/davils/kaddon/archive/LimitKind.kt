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
 * Which limit of [ArchiveLimits] an archive broke.
 *
 * @since 1.0.0
 */
public enum class LimitKind {
    /**
     * The archive has more bytes than [ArchiveLimits.archiveBytes].
     *
     * @since 1.0.0
     */
    ArchiveBytes,

    /**
     * The archive has more entries than [ArchiveLimits.entries].
     *
     * @since 1.0.0
     */
    Entries,

    /**
     * An entry inflates to more bytes than [ArchiveLimits.entryBytes].
     *
     * @since 1.0.0
     */
    EntryBytes,

    /**
     * The entries inflate to more bytes together than [ArchiveLimits.totalBytes].
     *
     * @since 1.0.0
     */
    TotalBytes,

    /**
     * The entries inflate to more than [ArchiveLimits.ratio] times the bytes of the archive, as a zip bomb does.
     *
     * @since 1.0.0
     */
    Ratio,

    /**
     * The name of an entry is longer than [ArchiveLimits.nameLength].
     *
     * @since 1.0.0
     */
    NameLength,

    /**
     * The name of an entry has more segments than [ArchiveLimits.depth].
     *
     * @since 1.0.0
     */
    Depth,
}
