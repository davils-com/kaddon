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

package com.davils.kaddon.core.service

import com.davils.kaddon.core.HostIdentity
import com.davils.kaddon.core.HostIdentityBuilder
import com.davils.kaddon.core.Limits
import com.davils.kaddon.core.ViolationCodes
import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.addon.createAddon
import com.davils.kaddon.core.fixture.HOST_NAME
import com.davils.kaddon.core.fixture.RecordingLogger
import com.davils.kaddon.core.fixture.checkEquality
import com.davils.kaddon.core.fixture.named
import com.davils.kaddon.core.fixture.recorderOf
import com.davils.kaddon.core.fixture.refusalsOf
import com.davils.kaddon.core.fixture.testHost
import com.davils.kaddon.core.fixture.withScope
import com.davils.konfetti.core.TopicKey
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.identity.UuidV7
import com.davils.kore.core.version.SemanticVersion
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val READER: String = "test.reader"
private const val STORAGE: String = "storage"
private const val STORED: String = "stored"
private const val READ: String = "storage.read"
private const val FIRST_ADDON: String = "test.addon-0"
private const val UNAWARE: String = "test.unaware"
private const val UPPER: String = "Storage"

private val Read = Capability(READ)
private val Write = Capability("storage.write")
private val Storage = hostService<String>(name = STORAGE, capability = Read)
private val Numbers = hostService<Int>(name = STORAGE, capability = Read)
private val Missing = hostService<String>(name = "missing", capability = Read)

private val Reader = createAddon<Services>(id = READER) {
    uses(Read)
    start { services }
}

private val Unaware = createAddon<Services>(id = UNAWARE) {
    start { services }
}

private val readerGrants = GrantPolicy.of { allow(AddonId(READER), Read) }

private fun deniedOf(
    host: HostIdentity,
    addon: AddonId = AddonId(READER),
    service: String = STORAGE,
    capability: Capability = Read,
) = ServiceEvent.Denied(host = host, addon = addon, service = service, capability = capability)

class ServicesTest : FunSpec({
    context("a service") {
        test("is handed to an addon that declared its capability and holds it") {
            withScope { scope ->
                val host = testHost(scope) {
                    grants(readerGrants)
                    service(Storage, STORED)
                    install(Reader)
                }
                host.start()
                val services = checkNotNull(host.addons.find(Reader))
                services.find(Storage) shouldBe STORED
                services.find(Numbers) shouldBe null
                services.find(Missing) shouldBe null
                services.toString() shouldBe "Services($READER)"
                host.stop()
            }
        }

        test("is denied to an addon that did not declare its capability or does not hold it") {
            withScope { scope ->
                val bus = testEventBus(scope)
                val recorder = recorderOf(scope, bus, ServiceEvent.TOPIC)
                val logger = RecordingLogger()
                val host = testHost(scope) {
                    telemetry { events = bus }
                    this.logger = logger
                    grants(GrantPolicy.of { allow(AddonId(UNAWARE), Read) })
                    service(Storage, STORED)
                    install(Reader)
                    install(Unaware)
                }
                host.start()
                checkNotNull(host.addons.find(Reader)).find(Storage) shouldBe null
                checkNotNull(host.addons.find(Unaware)).find(Storage) shouldBe null
                val denied = recorder.awaitCount(2).map { envelope -> envelope.payload }
                denied shouldBe listOf(
                    deniedOf(host.identity),
                    deniedOf(host.identity, addon = AddonId(UNAWARE)),
                )
                val logged = logger.records.filter { record -> record.message == "A service was denied to an addon" }
                logged.size shouldBe 2
                logged.none { record -> STORED in record.fields.toString() } shouldBe true
                host.stop()
            }
        }

        test("is denied when the grant policy fails") {
            withScope { scope ->
                val host = testHost(scope) {
                    grants { _, _ -> error("broken policy") }
                    service(Storage, STORED)
                    install(Reader)
                }
                host.start()
                checkNotNull(host.addons.find(Reader)).find(Storage) shouldBe null
                host.stop()
            }
        }
    }

    context("a host that is built") {
        test("refuses a second service of the same name and too many services") {
            refusalsOf {
                named()
                service(Storage, STORED)
                service(Numbers, 1)
            } shouldBe listOf("services[\"$STORAGE\"]" to ViolationCodes.DUPLICATE_SERVICE)
            refusalsOf {
                named()
                repeat(Limits.MAX_SERVICES + 2) { index ->
                    service(hostService<String>(name = "service-$index", capability = Write), STORED)
                }
            } shouldBe listOf("services" to ViolationCodes.TOO_MANY_SERVICES)
        }
    }

    context("a grant policy") {
        test("grants exactly what it allows and denies everything by default") {
            readerGrants.grants(AddonId(READER), Read) shouldBe true
            readerGrants.grants(AddonId(READER), Write) shouldBe false
            readerGrants.toString() shouldBe "GrantPolicy(grants=1)"
            GrantPolicy.DenyAll.grants(AddonId(READER), Read) shouldBe false
        }

        test("holds a limited number of grants") {
            shouldThrow<IllegalArgumentException> {
                GrantPolicy.of {
                    repeat(Limits.MAX_GRANTS + 1) { index -> allow(AddonId("test.addon-$index"), Read) }
                }
            }
            val repeated = GrantPolicy.of {
                repeat(Limits.MAX_GRANTS) { index -> allow(AddonId("test.addon-$index"), Read) }
                allow(AddonId(FIRST_ADDON), Read)
            }
            repeated.grants(AddonId(FIRST_ADDON), Read) shouldBe true
        }
    }

    context("the values of services") {
        test("have strict names and show no instance") {
            Read.name shouldBe READ
            Read.toString() shouldBe READ
            Storage.toString() shouldBe "HostService($STORAGE, capability=$READ)"
            Storage.type shouldBe String::class
            shouldThrow<IllegalArgumentException> { Capability(UPPER) }
            shouldThrow<IllegalArgumentException> { hostService<String>(name = UPPER, capability = Read) }
        }

        test("read a capability from text of any origin without throwing") {
            Capability.parseOrNull(READ) shouldBe Read
            val tooLong = "a".repeat(Limits.MAX_NAME_LENGTH + 1)
            val refused = listOf(UPPER, "", "storage..read", "storage.read.", tooLong)
            refused.forEach { text -> Capability.parseOrNull(text) shouldBe null }
        }

        test("are published as events that are equal by their content") {
            withScope { scope ->
                val host = testHost(scope) { }
                val builder = HostIdentityBuilder(UuidV7.random())
                builder.name = "beacon"
                builder.version = SemanticVersion.parse("1.0.0")
                val beacon = builder.build()
                val denied = deniedOf(host.identity)
                checkEquality(
                    denied,
                    deniedOf(host.identity),
                    deniedOf(beacon),
                    deniedOf(host.identity, addon = AddonId("test.other")),
                    deniedOf(host.identity, service = "other"),
                    deniedOf(host.identity, capability = Write),
                )
                denied.toString() shouldBe
                    "Denied(host=${host.identity}, addon=$READER, service=$STORAGE, capability=$READ)"
                ServiceEvent.TOPIC.toString() shouldBe TopicKey<ServiceEvent>("kaddon.service").toString()
                host.identity.name shouldBe HOST_NAME
            }
        }
    }
})
