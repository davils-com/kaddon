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

import java.util.jar.Attributes
import java.util.jar.Manifest

private const val SEALED: String = "true"

internal data class PackageAttributes(
    val specificationTitle: String?,
    val specificationVersion: String?,
    val specificationVendor: String?,
    val implementationTitle: String?,
    val implementationVersion: String?,
    val implementationVendor: String?,
    val isSealed: Boolean,
) {
    companion object {
        val NONE: PackageAttributes = PackageAttributes(
            specificationTitle = null,
            specificationVersion = null,
            specificationVendor = null,
            implementationTitle = null,
            implementationVersion = null,
            implementationVendor = null,
            isSealed = false,
        )

        fun of(manifest: Manifest, packageName: String): PackageAttributes {
            val path = packageName.replace(oldChar = '.', newChar = '/')
            val section = manifest.getAttributes("$path/")
            val main = manifest.mainAttributes
            val value: (Attributes.Name) -> String? = { name -> section?.getValue(name) ?: main.getValue(name) }
            val sealed = value(Attributes.Name.SEALED)
            return PackageAttributes(
                specificationTitle = value(Attributes.Name.SPECIFICATION_TITLE),
                specificationVersion = value(Attributes.Name.SPECIFICATION_VERSION),
                specificationVendor = value(Attributes.Name.SPECIFICATION_VENDOR),
                implementationTitle = value(Attributes.Name.IMPLEMENTATION_TITLE),
                implementationVersion = value(Attributes.Name.IMPLEMENTATION_VERSION),
                implementationVendor = value(Attributes.Name.IMPLEMENTATION_VENDOR),
                isSealed = SEALED.equals(sealed, ignoreCase = true),
            )
        }
    }
}
