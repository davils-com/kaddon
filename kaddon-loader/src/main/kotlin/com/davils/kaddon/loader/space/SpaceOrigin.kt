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

package com.davils.kaddon.loader.space

import com.davils.kaddon.archive.ArchiveDigest
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.AddonOrigin
import com.davils.kaddon.loader.internal.ContextLoader
import com.davils.kaddon.loader.internal.SpaceRelease
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext

/**
 * The origin of an addon loaded from an archive into a [ClassSpace], which the host owns from the load on.
 *
 * Its [context] sets the context class loader of every thread that runs a suspending callback of the addon to the
 * space and restores the previous one when the callback suspends or ends; [enter] does the same around the setup and
 * the entry point of the addon. [release] closes the space exactly once, drops the reference of the origin to it and
 * hands it to the detection of retained class spaces of its loader. After the release, the origin holds nothing of the
 * space: a handle that still names the origin keeps no class of the addon reachable.
 *
 * Only Kaddon creates one. Thread-safe.
 *
 * @param space the class space of the addon.
 * @param onRelease what the loader of the space does once the origin is released.
 * @since 1.0.0
 */
public class SpaceOrigin internal constructor(
    space: ClassSpace,
    private val onRelease: SpaceRelease,
) : AddonOrigin {
    private val held: AtomicReference<ClassSpace?> = AtomicReference(space)

    /**
     * The id of the addon.
     *
     * @since 1.0.0
     */
    public val addon: AddonId = space.addon

    /**
     * The digest of the archive of the addon.
     *
     * @since 1.0.0
     */
    public val digest: ArchiveDigest = space.digest

    /**
     * The class space of the addon, or `null` once the origin was released. Whoever keeps the space after the
     * release keeps it from being collected, and it is reported as retained.
     *
     * @since 1.0.0
     */
    public val space: ClassSpace? get() = held.get()

    /**
     * The digest of the archive, such as `sha256:9f86…`.
     *
     * @since 1.0.0
     */
    override val description: String = digest.toString()

    /**
     * Sets the context class loader of the thread to the space while a callback of the addon runs, as long as the
     * origin was not released.
     *
     * @since 1.0.0
     */
    override val context: CoroutineContext = ContextLoader(held)

    /**
     * Runs [block] with the context class loader of the current thread set to the space, and restores the previous
     * one afterwards, also when [block] throws. After the release it only runs [block].
     *
     * @param T the result of [block].
     * @param block the code of the addon.
     * @return what [block] returns.
     * @since 1.0.0
     */
    override fun <T> enter(block: () -> T): T {
        val thread = Thread.currentThread()
        val previous = thread.contextClassLoader
        thread.contextClassLoader = held.get() ?: previous
        try {
            return block()
        } finally {
            thread.contextClassLoader = previous
        }
    }

    /**
     * Closes the space, drops it and hands it to the detection of retained class spaces, once; every further call
     * does nothing.
     *
     * @since 1.0.0
     */
    override suspend fun release() {
        val space = held.getAndSet(null) ?: return
        space.close()
        onRelease.released(origin = this, space = space)
    }

    /**
     * Shows the addon, the digest and whether the origin was released.
     *
     * @return the origin as text.
     * @since 1.0.0
     */
    override fun toString(): String = "SpaceOrigin(addon=$addon, digest=$digest, isReleased=${held.get() == null})"
}
