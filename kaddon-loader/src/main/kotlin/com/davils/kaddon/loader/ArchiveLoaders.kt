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

package com.davils.kaddon.loader

import com.davils.kaddon.core.Host

/**
 * Creates an [ArchiveLoader] for [host] that [block] describes, validated at once.
 *
 * ```
 * val loader = archiveLoader(host) {
 *     verifier = SignedArchiveVerifier(anchors)
 *     visibility {
 *         shared { share("com.acme.api") }
 *         platform { denyModule("java.desktop") }
 *     }
 *     timeouts { release = 2.minutes }
 * }
 * val handle = loader.load(ArchiveSource.of(bytes))
 * ```
 *
 * @param host the host the addons run in.
 * @param block describes the loader; it must name a verifier.
 * @return the loader.
 * @throws com.davils.kore.core.validation.report.ValidationException if the verifier is missing, a timeout lies
 *   outside its bounds or a package or module name is invalid, with every problem reported at once.
 * @since 1.0.0
 */
public fun archiveLoader(host: Host, block: ArchiveLoaderBuilder.() -> Unit): ArchiveLoader {
    val builder = ArchiveLoaderBuilder(host)
    builder.block()
    return builder.build()
}
