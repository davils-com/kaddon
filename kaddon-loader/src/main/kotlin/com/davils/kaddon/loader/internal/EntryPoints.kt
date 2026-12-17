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

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonEntry
import com.davils.kaddon.loader.ArchiveLoadFailure
import com.davils.kaddon.loader.EntryProblem
import com.davils.kaddon.loader.space.ClassSpace
import com.davils.kaddon.loader.space.SpaceOrigin
import com.davils.kaddon.loader.visibility.Route
import com.davils.kaddon.manifest.AddonManifest
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import java.lang.invoke.MethodHandles
import java.lang.reflect.Constructor
import java.lang.reflect.Modifier

private val ENTRY_RULES: List<Pair<EntryProblem, (Class<*>) -> Boolean>> = listOf(
    EntryProblem.NotPublic to { type -> !Modifier.isPublic(type.modifiers) },
    EntryProblem.Abstract to { type -> Modifier.isAbstract(type.modifiers) },
    EntryProblem.NotAddonEntry to { type -> !AddonEntry::class.java.isAssignableFrom(type) },
)

internal fun entryOf(
    space: ClassSpace,
    origin: SpaceOrigin,
    manifest: AddonManifest,
): Outcome<Addon<*, *, *>, ArchiveLoadFailure> {
    val type = typeOf(space = space, origin = origin, name = manifest.entry)
    val constructor = type.flatMap(::constructorOf)
    val created = constructor.flatMap { found -> createdBy(origin, found) }
    return created.flatMap { addon -> matching(addon, manifest) }
}

private fun typeOf(space: ClassSpace, origin: SpaceOrigin, name: String): Outcome<Class<*>, ArchiveLoadFailure> {
    if (space.visibility.route(name) != Route.Own) return invalid(EntryProblem.Foreign)
    val loaded = origin.enter { isolated { space.ownClass(name) } }
    return loaded.fold(onSuccess = ::checked, onFailure = ::failedOrMissing)
}

private fun checked(type: Class<*>): Outcome<Class<*>, ArchiveLoadFailure> {
    val broken = ENTRY_RULES.firstOrNull { (_, isBroken) -> isBroken(type) } ?: return Outcome.Success(type)
    return invalid(broken.first)
}

private fun constructorOf(type: Class<*>): Outcome<Constructor<*>, ArchiveLoadFailure> {
    val constructor = isolated { type.getConstructor() }
    val found = constructor.getOrNull() ?: return invalid(EntryProblem.NoPublicConstructor)
    return Outcome.Success(found)
}

private fun createdBy(origin: SpaceOrigin, constructor: Constructor<*>): Outcome<Addon<*, *, *>, ArchiveLoadFailure> {
    val created = origin.enter { isolated { addonOf(constructor) } }
    return created.fold(
        onSuccess = { addon -> Outcome.Success(addon) },
        onFailure = { cause -> Outcome.Failure(ArchiveLoadFailure.EntryFailed(cause::class)) },
    )
}

private fun matching(addon: Addon<*, *, *>, manifest: AddonManifest): Outcome<Addon<*, *, *>, ArchiveLoadFailure> {
    if (addon.id == manifest.id) return Outcome.Success(addon)
    return Outcome.Failure(ArchiveLoadFailure.WrongAddon(expected = manifest.id, actual = addon.id))
}

private fun addonOf(constructor: Constructor<*>): Addon<*, *, *> {
    val lookup = MethodHandles.publicLookup()
    val instance = lookup.unreflectConstructor(constructor).invoke()
    val entry = AddonEntry::class.java.cast(instance)
    val addon = entry.addon()
    val _ = addon.id
    return addon
}

private fun failedOrMissing(cause: Throwable): Outcome<Class<*>, ArchiveLoadFailure> {
    if (cause is ClassNotFoundException) return invalid(EntryProblem.Missing)
    return Outcome.Failure(ArchiveLoadFailure.EntryFailed(cause::class))
}

private fun invalid(problem: EntryProblem): Outcome<Nothing, ArchiveLoadFailure> =
    Outcome.Failure(ArchiveLoadFailure.InvalidEntry(problem))
