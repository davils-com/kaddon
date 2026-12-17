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
 * Creates an [ArchiveReader] that [block] describes, validated at once.
 *
 * ```
 * val reader = archiveReader {
 *     events = host.events
 *     limits { archiveBytes = 16 * 1_024 * 1_024 }
 * }
 * val archive = reader.read(ArchiveSource.of(bytes))
 * ```
 *
 * @param block describes the reader; every value has a default.
 * @return the reader.
 * @throws com.davils.kore.core.validation.report.ValidationException if a limit lies outside its maximum in [Limits],
 *   with every problem reported at once.
 * @since 1.0.0
 */
public fun archiveReader(block: ArchiveReaderBuilder.() -> Unit = {}): ArchiveReader {
    val builder = ArchiveReaderBuilder()
    builder.block()
    return builder.build()
}
