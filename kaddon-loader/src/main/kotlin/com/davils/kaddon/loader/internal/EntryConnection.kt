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
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.net.URLConnection
import java.util.concurrent.atomic.AtomicReference

internal class EntryConnection(
    url: URL,
    private val entries: AtomicReference<Map<String, ByteString>?>,
    private val name: String,
) : URLConnection(url) {
    override fun connect() {
        connected = true
    }

    override fun getInputStream(): InputStream {
        val bytes = bytes() ?: throw IOException(GONE)
        return ByteArrayInputStream(bytes.toByteArray())
    }

    override fun getContentLengthLong(): Long {
        val bytes = bytes() ?: return UNKNOWN
        return bytes.size.toLong()
    }

    private fun bytes(): ByteString? {
        val held = entries.get() ?: return null
        return held[name]
    }

    private companion object {
        private const val GONE: String = "The class space of the entry was closed"
        private const val UNKNOWN: Long = -1L
    }
}
