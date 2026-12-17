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

import com.davils.kaddon.core.Host
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.loader.ArchiveLoader
import com.davils.kaddon.loader.Limits
import com.davils.kaddon.loader.LoaderEvent
import com.davils.kaddon.loader.TimeoutsBuilder
import com.davils.kaddon.loader.fixture.TOUCH_METHOD
import com.davils.kaddon.loader.fixture.awaitEvent
import com.davils.kaddon.loader.fixture.collect
import com.davils.kaddon.loader.fixture.entryOf
import com.davils.kaddon.loader.fixture.loaded
import com.davils.kaddon.loader.fixture.plainClass
import com.davils.kaddon.loader.fixture.protectedCall
import com.davils.kaddon.loader.fixture.spaceOf
import com.davils.kaddon.loader.fixture.touchingClass
import com.davils.kaddon.loader.fixture.valuesOf
import com.davils.kaddon.loader.fixture.withLoader
import com.davils.kaddon.loader.internal.Denials
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.io.bytestring.ByteString
import kotlinx.io.bytestring.encodeToByteString
import java.io.IOException
import java.lang.reflect.InvocationTargetException
import java.util.Enumeration
import kotlin.time.Duration.Companion.milliseconds

private const val BILLING: String = "addons.billing"
private const val DATA: String = "addons/billing/data.txt"
private const val SERVICE: String = "META-INF/services/addons.Service"
private const val ROOT: String = "root.txt"
private const val DENIED: String = "com.davils.kaddon.loader.ArchiveLoader"
private const val LOADER: String = "com.davils.kaddon.loader"
private const val LOADER_INTERNAL: String = "com.davils.kaddon.loader.internal.Denials"
private const val CORE_INTERNAL: String = "com.davils.kaddon.core.internal.Assembly"
private const val CONNECTION: String = "java.sql.Connection"
private const val UNSAFE: String = "sun.misc.Unsafe"
private const val DENIALS: String = "kaddon.loader.denials"
private const val CONTENT: String = "the data of billing"

private fun resources(): Map<String, ByteString> = mapOf(
    DATA to CONTENT.encodeToByteString(),
    SERVICE to CONTENT.encodeToByteString(),
    ROOT to CONTENT.encodeToByteString(),
    "META-INF/ADDON.SF" to CONTENT.encodeToByteString(),
    "META-INF/SIG-ADDON" to CONTENT.encodeToByteString(),
)

class ClassSpaceTest : FunSpec({
    context("the platform seen by a class space") {
        test("gives the classes of the modules of the platform") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING)
                space.loadClass("java.lang.String") shouldBeSameInstanceAs String::class.java
                space.loadClass(CONNECTION).classLoader shouldBe ClassLoader.getPlatformClassLoader()
            }
        }

        test("denies the internals of the JDK and the packages its modules do not export") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING)
                listOf("jdk.internal.misc.Unsafe", UNSAFE, "sun.nio.ch.Net", "sun.reflect.Reflection").forEach { name ->
                    shouldThrow<ClassNotFoundException> { space.loadClass(name) }
                }
            }
        }

        test("denies the packages and modules the application denies and allows the defaults to be dropped") {
            withLoader(platform = { hasDefaults = false }) { bench ->
                bench.spaceOf(BILLING).loadClass(UNSAFE).name shouldBe UNSAFE
            }
            withLoader(platform = { denyModule("java.sql") }) { bench ->
                shouldThrow<ClassNotFoundException> { bench.spaceOf(BILLING).loadClass(CONNECTION) }
            }
            withLoader(platform = { deny("java.sql") }) { bench ->
                shouldThrow<ClassNotFoundException> { bench.spaceOf(BILLING).loadClass(CONNECTION) }
            }
        }
    }

    context("the host seen by a class space") {
        test("gives the classes of the shared packages from the loader of the host") {
            withLoader { bench ->
                bench.spaceOf(BILLING).loadClass(Host::class.java.name) shouldBeSameInstanceAs Host::class.java
            }
        }

        test("denies every other class, publishes the denial and counts it") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING)
                val refusal = shouldThrow<ClassNotFoundException> { space.loadClass(DENIED) }
                refusal.message shouldBe "\"$DENIED\""
                val denied = bench.awaitEvent<LoaderEvent.Denied>()
                denied.addon shouldBe AddonId(BILLING)
                denied.className shouldBe "\"$DENIED\""
                denied.denials shouldBe 1
                val meters = bench.host.meters
                meters.valuesOf(DENIALS).values.single() shouldBe 1.0
            }
        }

        test("denies the internal packages under a shared package, publishes the denial and counts it") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING)
                space.loadClass(Host::class.java.name) shouldBeSameInstanceAs Host::class.java
                val refusal = shouldThrow<ClassNotFoundException> { space.loadClass(CORE_INTERNAL) }
                refusal.message shouldBe "\"$CORE_INTERNAL\""
                val denied = bench.awaitEvent<LoaderEvent.Denied>()
                denied.className shouldBe "\"$CORE_INTERNAL\""
                val meters = bench.host.meters
                meters.valuesOf(DENIALS).values.single() shouldBe 1.0
            }
        }

        test("denies the internal packages under a package the application shares unless it names them in full") {
            withLoader(shared = { share(LOADER) }) { bench ->
                val space = bench.spaceOf(BILLING)
                space.loadClass(DENIED) shouldBeSameInstanceAs ArchiveLoader::class.java
                shouldThrow<ClassNotFoundException> { space.loadClass(LOADER_INTERNAL) }
            }
            withLoader(shared = { share("$LOADER.internal") }) { bench ->
                val space = bench.spaceOf(BILLING)
                space.loadClass(LOADER_INTERNAL) shouldBeSameInstanceAs Denials::class.java
                shouldThrow<ClassNotFoundException> { space.loadClass(DENIED) }
            }
        }

        test("publishes a bounded number of denials but counts every one") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING)
                val attempts = Limits.MAX_DENIAL_EVENTS + 4
                repeat(attempts) { _ -> shouldThrow<ClassNotFoundException> { space.loadClass(DENIED) } }
                val _ = bench.events.awaitCount(Limits.MAX_DENIAL_EVENTS)
                collect()
                bench.events.payloads.filterIsInstance<LoaderEvent.Denied>() shouldHaveSize Limits.MAX_DENIAL_EVENTS
                val meters = bench.host.meters
                meters.valuesOf(DENIALS).values.single() shouldBe attempts.toDouble()
            }
        }

        test("denies a class its own classes link against") {
            withLoader { bench ->
                val linking = "$BILLING.Linking"
                val touching = touchingClass(name = linking, target = DENIED)
                val space = bench.spaceOf(BILLING, entries = mapOf(entryOf(linking) to touching))
                val touch = space.loadClass(linking).getMethod(TOUCH_METHOD)
                val failure = shouldThrow<InvocationTargetException> { touch.invoke(null) }
                (failure.targetException is NoClassDefFoundError) shouldBe true
            }
        }
    }

    context("the names a class space is asked for") {
        test("that are hostile or not binary names are refused with a safe message") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING)
                val names = HostileFragments.all.map { fragment -> "$BILLING.$fragment" } + listOf("", "a..b", "a/b")
                names.forEach { name ->
                    val refusal = shouldThrow<ClassNotFoundException> { space.loadClass(name) }
                    isSafeToShow(refusal.message.orEmpty()) shouldBe true
                }
            }
        }

        test("never fail with anything but a missing class") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING)
                checkAll(Arb.string()) { name ->
                    val loaded = runCatching { space.loadClass(name) }
                    val failure = loaded.exceptionOrNull()
                    (failure == null || failure is ClassNotFoundException) shouldBe true
                }
            }
        }
    }

    context("the own classes of a class space") {
        test("are defined once by the space") {
            withLoader { bench ->
                val name = "$BILLING.Own"
                val space = bench.spaceOf(BILLING, entries = mapOf(entryOf(name) to plainClass(name)))
                val own = space.loadClass(name)
                own.classLoader shouldBeSameInstanceAs space
                space.loadClass(name) shouldBeSameInstanceAs own
                Class.forName(name, true, space) shouldBeSameInstanceAs own
                val loadClass = ClassSpace::class.java.getDeclaredMethod(
                    "loadClass",
                    String::class.java,
                    Boolean::class.javaPrimitiveType,
                )
                loadClass.isAccessible = true
                loadClass.invoke(space, name, true) shouldBeSameInstanceAs own
                shouldThrow<ClassNotFoundException> { space.loadClass("$BILLING.Missing") }
                shouldThrow<ClassNotFoundException> { space.ownClass("java.lang.String") }
                val found = shouldThrow<InvocationTargetException> {
                    space.protectedCall(method = "findClass", name = name)
                }
                (found.targetException is ClassNotFoundException) shouldBe true
            }
        }

        test("load in parallel and never from a native library") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING)
                space.isRegisteredAsParallelCapable shouldBe true
                space.protectedCall(method = "findLibrary", name = "net") shouldBe null
            }
        }
    }

    context("the resources of a class space") {
        test("are served from memory") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING, entries = resources())
                listOf(DATA, SERVICE, ROOT).forEach { name ->
                    val url = checkNotNull(space.getResource(name))
                    url.protocol shouldBe "kaddon"
                    url.toString() shouldStartWith "kaddon:"
                    url.openStream().use { stream -> stream.readAllBytes().decodeToString() } shouldBe CONTENT
                    val connection = url.openConnection()
                    connection.connect()
                    connection.contentLengthLong shouldBe CONTENT.length.toLong()
                    space.getResources(name).toList() shouldHaveSize 1
                    space.protectedCall(method = "findResource", name = name) shouldBe url
                    val all = checkNotNull(space.protectedCall(method = "findResources", name = name)) as Enumeration<*>
                    all.toList() shouldHaveSize 1
                }
                space.getResourceAsStream(DATA)?.use { stream -> stream.readAllBytes().size } shouldBe CONTENT.length
            }
        }

        test("leave out the manifest and the signatures of the archive and what is not in it") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING, entries = resources())
                listOf("META-INF/MANIFEST.MF", "META-INF/ADDON.SF", "META-INF/SIG-ADDON", "addons/billing/no.txt")
                    .forEach { name -> space.getResource(name) shouldBe null }
            }
        }

        test("follow the routes of classes") {
            withLoader { bench ->
                val space = bench.spaceOf(BILLING)
                val hostResource = "com/davils/kaddon/core/Host.class"
                space.getResource(hostResource) shouldNotBe null
                space.getResources(hostResource).toList() shouldNotBe emptyList<Any>()
                space.getResource("java/sql/Connection.class") shouldNotBe null
                space.getResources("java/sql/Connection.class").toList() shouldNotBe emptyList<Any>()
                space.getResource("com/davils/kaddon/loader/ArchiveLoader.class") shouldBe null
                val denied = space.getResources("com/davils/kaddon/loader/ArchiveLoader.class")
                denied.toList().shouldBeEmpty()
            }
        }
    }

    context("a closed class space") {
        test("refuses every class and resource, also the ones it gave before") {
            withLoader { bench ->
                val name = "$BILLING.Own"
                val space = bench.spaceOf(BILLING, entries = mapOf(entryOf(name) to plainClass(name)) + resources())
                val _ = space.loadClass(name)
                val url = checkNotNull(space.getResource(DATA))
                space.close()
                space.isClosed shouldBe true
                shouldThrow<ClassNotFoundException> { space.loadClass(name) }
                shouldThrow<ClassNotFoundException> { space.ownClass(name) }
                space.getResource(DATA) shouldBe null
                val closed = space.getResources(DATA)
                closed.toList().shouldBeEmpty()
                space.protectedCall(method = "findResource", name = DATA) shouldBe null
                shouldThrow<IOException> { url.openStream() }
                url.openConnection().contentLengthLong shouldBe -1
                space.toString() shouldBe "ClassSpace(addon=$BILLING, digest=${space.digest}, isClosed=true)"
            }
        }
    }

    context("a released class space that stays reachable") {
        test("is reported once the release timeout passed") {
            val timeouts: TimeoutsBuilder.() -> Unit = {
                release = 200.milliseconds
                poll = 10.milliseconds
            }
            withLoader(configure = { _ -> timeouts(timeouts) }) { bench ->
                val handle = bench.loaded(BILLING)
                val space = spaceOf(handle)
                val _ = bench.loader.unload(AddonId(BILLING))
                val retained = bench.awaitEvent<LoaderEvent.Retained>()
                retained.addon shouldBe AddonId(BILLING)
                retained.digest shouldBe space.digest
                val meters = bench.host.meters
                meters.valuesOf("kaddon.loader.retained").values.single() shouldBe 1.0
                space.isClosed shouldBe true
            }
        }
    }

    context("an archive loader and its spaces") {
        test("name the archive loader") {
            ArchiveLoader::class.java.name shouldBe DENIED
        }
    }
})
