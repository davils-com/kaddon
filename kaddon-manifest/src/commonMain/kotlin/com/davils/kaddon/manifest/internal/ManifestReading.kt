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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.manifest.internal

import com.davils.kaddon.manifest.Limits
import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.manifest.Vendor
import com.davils.kaddon.manifest.codec.MalformedReason
import com.davils.kaddon.manifest.codec.ManifestFailure
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.outcome.Outcome
import com.davils.krypt.jose.JoseFailure
import com.davils.krypt.jose.JoseLimits
import com.davils.krypt.jose.JsonValue
import com.davils.krypt.jose.StrictJson
import kotlinx.io.bytestring.ByteString

private const val ROOT: String = ""

private val JSON_LIMITS: JoseLimits = JoseLimits(
    maximumBytes = Limits.MAX_BYTES,
    maximumDepth = Limits.MAX_DEPTH,
    maximumMembers = Limits.MAX_ENTRIES,
    maximumStringLength = Limits.MAX_STRING_LENGTH,
)

internal fun readDraft(bytes: ByteString): Outcome<ManifestDraft, ManifestFailure> {
    if (bytes.size > Limits.MAX_BYTES) return Outcome.Failure(ManifestFailure.TooLarge(bytes.size))
    return when (val parsed = StrictJson.decode(bytes, JSON_LIMITS)) {
        is Outcome.Success -> structureOf(parsed.value)
        is Outcome.Failure -> Outcome.Failure(ManifestFailure.Malformed(reasonOf(parsed.failure), ROOT))
    }
}

private fun reasonOf(failure: JoseFailure): MalformedReason {
    if (failure == JoseFailure.LimitExceeded) return MalformedReason.OverLimit
    return MalformedReason.Syntax
}

private fun structureOf(value: JsonValue): Outcome<ManifestDraft, ManifestFailure> = try {
    draftOf(value)
} catch (refusal: Refusal) {
    Outcome.Failure(ManifestFailure.Malformed(refusal.reason, refusal.at))
}

private fun draftOf(value: JsonValue): Outcome<ManifestDraft, ManifestFailure> {
    val document = value as? JsonValue.Object ?: throw Refusal(MalformedReason.WrongType, ROOT)
    val schema = schemaOf(document)
    if (schema != Manifests.SCHEMA.toLong()) return Outcome.Failure(ManifestFailure.UnsupportedSchema(schema))
    val members = Members(document, ROOT, JsonNames.MANIFEST)
    val texts = DraftTexts(
        id = members.text(JsonNames.ID),
        version = members.text(JsonNames.VERSION),
        name = members.text(JsonNames.NAME),
        description = members.optionalText(JsonNames.DESCRIPTION),
        vendor = members.member(JsonNames.VENDOR, JsonNames.VENDOR_MEMBERS)?.let(::vendorOf),
        license = members.optionalText(JsonNames.LICENSE),
        host = members.optionalText(JsonNames.HOST),
        api = members.text(JsonNames.API),
        entry = members.text(JsonNames.ENTRY),
        dependencies = members.objects(JsonNames.DEPENDENCIES, JsonNames.DEPENDENCY).map(::dependencyOf),
        exports = members.texts(JsonNames.EXPORTS),
        capabilities = members.texts(JsonNames.CAPABILITIES),
        isolation = members.optionalText(JsonNames.ISOLATION),
    )
    return Outcome.Success(ManifestDraft(texts))
}

private fun schemaOf(document: JsonValue.Object): Long {
    val found = document[JsonNames.SCHEMA] ?: throw Refusal(MalformedReason.MissingMember, JsonNames.SCHEMA)
    val schema = found as? JsonValue.Integer ?: throw Refusal(MalformedReason.WrongType, JsonNames.SCHEMA)
    return schema.value
}

private fun vendorOf(members: Members): Vendor =
    Vendor(name = members.text(JsonNames.NAME), url = members.optionalText(JsonNames.URL))

private fun dependencyOf(members: Members): DraftDependency = DraftDependency(
    id = members.text(JsonNames.ID),
    range = members.text(JsonNames.RANGE),
    isOptional = members.flag(JsonNames.OPTIONAL),
)
