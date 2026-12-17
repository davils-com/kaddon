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

package com.davils.kaddon.loader.internal

import kotlinx.io.bytestring.ByteString
import java.net.URI
import java.net.URL
import java.security.CodeSigner
import java.security.CodeSource
import java.security.Permissions
import java.security.ProtectionDomain
import java.util.concurrent.atomic.AtomicReference
import java.util.jar.Manifest

internal class SpaceContent(
    entries: Map<String, ByteString>,
    private val hex: String,
    signers: List<CodeSigner>,
    private val manifest: Manifest?,
) {
    private val held: AtomicReference<Map<String, ByteString>?> = AtomicReference(entries)
    private val base: URL = urlOf(name = "")

    val domain: ProtectionDomain = ProtectionDomain(CodeSource(base, signers.toTypedArray()), Permissions())

    val isClosed: Boolean get() = held.get() == null

    fun close() {
        held.set(null)
    }

    fun classBytes(className: String): ByteArray? {
        val bytes = bytesOf(entryOf(className)) ?: return null
        return bytes.toByteArray()
    }

    fun resource(name: String): URL? {
        if (bytesOf(name) == null) return null
        return urlOf(name)
    }

    fun attributesOf(packageName: String): PackageAttributes {
        val found = manifest ?: return PackageAttributes.NONE
        return PackageAttributes.of(found, packageName)
    }

    fun sealBaseOf(attributes: PackageAttributes): URL? = base.takeIf { attributes.isSealed }

    private fun bytesOf(name: String): ByteString? {
        val entries = held.get() ?: return null
        return entries[name]
    }

    private fun urlOf(name: String): URL {
        val uri = URI(SCHEME, "$hex/$name", null)
        return URL.of(uri, EntryHandler(entries = held, name = name))
    }

    private companion object {
        private const val SCHEME: String = "kaddon"
    }
}
