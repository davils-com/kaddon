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
import com.davils.kaddon.loader.internal.DenialSink
import com.davils.kaddon.loader.internal.SpaceContent
import com.davils.kaddon.loader.internal.packageOf
import com.davils.kaddon.loader.internal.shown
import com.davils.kaddon.loader.visibility.Route
import com.davils.kaddon.loader.visibility.VisibilityPolicy
import java.net.URL
import java.util.Collections
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap

/**
 * The class loader of one addon archive: it defines the classes of the archive from the entries in memory and takes
 * every other class from where its [visibility] routes it, never from a parent. It has no parent, so nothing is
 * delegated implicitly, and it never reads a file.
 *
 * A class space defines a class only from its own archive and only in a package the archive owns: never a class of
 * `java`, `javax`, `kotlin`, of a package of the JDK, of a shared package or of a package a dependency exports. A
 * class it may not see fails with a `ClassNotFoundException` whose message is the escaped name, and the denial is
 * counted and reported as [com.davils.kaddon.loader.LoaderEvent.Denied]. It serves resources by the same routes, its
 * own as `kaddon:` URLs that serve the bytes of the entry and never resolve to a file, and it never serves the
 * signature files or `META-INF/MANIFEST.MF` of its archive. It finds no native library itself; the JDK may still load
 * one from its own library path for a class of the space, which a class space cannot prevent.
 *
 * Every package is defined once, with the attributes and the sealing of the `META-INF/MANIFEST.MF` of the archive if
 * it has one, and every class with the code source of the archive, named `kaddon:<digest>/` and holding the code
 * signers its verifier accepted.
 *
 * A class space is not a sandbox. It separates what an addon can name and link against; code in the same JVM can
 * still use the reflection, threads, memory and native access the JVM gives it. Code that cannot be trusted runs in a
 * process of its own.
 *
 * Only Kaddon creates a class space, and its [SpaceOrigin] closes it when the addon is released. Once [close]d, it
 * drops its entries and refuses every further class with a `ClassNotFoundException` and every resource.
 *
 * Thread-safe and parallel capable: the load of a class is synchronized per class name.
 *
 * @property addon the id of the addon of the archive.
 * @property digest the digest of the archive.
 * @property visibility the policy that routes every class and resource the space is asked for.
 * @since 1.0.0
 */
public class ClassSpace internal constructor(
    public val addon: AddonId,
    public val digest: ArchiveDigest,
    public val visibility: VisibilityPolicy,
    private val content: SpaceContent,
    private val hostLoader: ClassLoader,
    private val denials: DenialSink,
) : ClassLoader(NAME_PREFIX + addon.value, null) {
    private val platformLoader: ClassLoader = ClassLoader.getPlatformClassLoader()
    private val packages: MutableMap<String, Package> = ConcurrentHashMap()

    /**
     * Whether the space was closed.
     *
     * @since 1.0.0
     */
    public val isClosed: Boolean get() = content.isClosed

    /**
     * Loads the class [name] from where [visibility] routes it, synchronized on the name.
     *
     * @param name the binary name of the class.
     * @param resolve whether to link the class.
     * @return the class.
     * @throws ClassNotFoundException if the class is denied, not found or the space is closed.
     * @since 1.0.0
     */
    override fun loadClass(name: String, resolve: Boolean): Class<*> {
        synchronized(getClassLoadingLock(name)) {
            val found = located(name)
            if (resolve) resolveClass(found)
            return found
        }
    }

    /**
     * Refuses every class: a class space finds its classes only through [loadClass].
     *
     * @param name the binary name of the class.
     * @return never.
     * @throws ClassNotFoundException always.
     * @since 1.0.0
     */
    override fun findClass(name: String): Class<*> = throw ClassNotFoundException(shown(name))

    /**
     * Finds no native library: a class space brings no native code.
     *
     * @param libname the name of the library.
     * @return `null`.
     * @since 1.0.0
     */
    override fun findLibrary(libname: String): String? = null

    /**
     * Returns the resource [name] from where [visibility] routes it.
     *
     * @param name the name of the resource, such as `com/acme/billing/rates.json`.
     * @return the URL of the resource, or `null` if it is denied, not found or the space is closed.
     * @since 1.0.0
     */
    override fun getResource(name: String): URL? {
        if (content.isClosed) return null
        return when (val route = visibility.routeResource(name)) {
            Route.Platform -> platformLoader.getResource(name)
            Route.Host -> hostLoader.getResource(name)
            is Route.Dependency -> route.space.ownResource(name)
            Route.Own -> ownResource(name)
            Route.Denied -> null
        }
    }

    /**
     * Returns every resource [name] from where [visibility] routes it.
     *
     * @param name the name of the resource.
     * @return the URLs of the resource, none if it is denied, not found or the space is closed.
     * @since 1.0.0
     */
    override fun getResources(name: String): Enumeration<URL> {
        if (content.isClosed) return Collections.emptyEnumeration()
        return when (val route = visibility.routeResource(name)) {
            Route.Platform -> platformLoader.getResources(name)
            Route.Host -> hostLoader.getResources(name)
            is Route.Dependency -> enumerationOf(route.space.ownResource(name))
            Route.Own -> enumerationOf(ownResource(name))
            Route.Denied -> Collections.emptyEnumeration()
        }
    }

    /**
     * Returns the resource [name] of the own archive of the space only.
     *
     * @param name the name of the resource.
     * @return the URL of the resource, or `null`.
     * @since 1.0.0
     */
    override fun findResource(name: String): URL? = ownResource(name)

    /**
     * Returns the resource [name] of the own archive of the space only.
     *
     * @param name the name of the resource.
     * @return the URL of the resource, if there is one.
     * @since 1.0.0
     */
    override fun findResources(name: String): Enumeration<URL> = enumerationOf(ownResource(name))

    /**
     * Closes the space: it drops its entries and refuses every further class and resource. Classes it defined
     * already stay usable by whoever holds them. Closing twice does nothing.
     *
     * @since 1.0.0
     */
    public fun close() {
        content.close()
    }

    /**
     * Shows the addon, the digest and whether the space is closed.
     *
     * @return the space as text.
     * @since 1.0.0
     */
    override fun toString(): String = "ClassSpace(addon=$addon, digest=$digest, isClosed=$isClosed)"

    internal fun ownClass(name: String): Class<*> {
        synchronized(getClassLoadingLock(name)) {
            checkOpen(name)
            val isOwn = visibility.route(name) == Route.Own
            if (!isOwn) throw ClassNotFoundException(shown(name))
            return findLoadedClass(name) ?: defined(name)
        }
    }

    internal fun ownResource(name: String): URL? = content.resource(name)

    private fun located(name: String): Class<*> {
        checkOpen(name)
        val loaded = findLoadedClass(name)
        if (loaded != null) return loaded
        return when (val route = visibility.route(name)) {
            Route.Platform -> platformLoader.loadClass(name)
            Route.Host -> hostLoader.loadClass(name)
            is Route.Dependency -> route.space.ownClass(name)
            Route.Own -> defined(name)
            Route.Denied -> throw denied(name)
        }
    }

    private fun checkOpen(name: String) {
        if (content.isClosed) throw ClassNotFoundException(shown(name))
    }

    private fun defined(name: String): Class<*> {
        val bytes = content.classBytes(name) ?: throw ClassNotFoundException(shown(name))
        val packageName = packageOf(name)
        val _ = packages.computeIfAbsent(packageName, ::definedPackage)
        return defineClass(name, bytes, 0, bytes.size, content.domain)
    }

    private fun definedPackage(name: String): Package {
        val attributes = content.attributesOf(name)
        return definePackage(
            name,
            attributes.specificationTitle,
            attributes.specificationVersion,
            attributes.specificationVendor,
            attributes.implementationTitle,
            attributes.implementationVersion,
            attributes.implementationVendor,
            content.sealBaseOf(attributes),
        )
    }

    private fun denied(name: String): ClassNotFoundException {
        val shownName = shown(name)
        denials.denied(shownName)
        return ClassNotFoundException(shownName)
    }

    private companion object {
        private const val NAME_PREFIX: String = "kaddon."

        init {
            registerAsParallelCapable()
        }

        private fun enumerationOf(url: URL?): Enumeration<URL> = Collections.enumeration(listOfNotNull(url))
    }
}
