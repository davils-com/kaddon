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

package com.davils.kaddon.core.internal

import com.davils.kaddon.core.addon.AddonId
import com.davils.kaddon.core.service.Capability
import com.davils.kaddon.core.service.HostService
import com.davils.kaddon.core.service.ServiceEvent
import com.davils.kaddon.core.service.Services
import com.davils.kore.core.failure.isolated

internal class ServiceAccess(
    private val environment: Environment,
    private val id: AddonId,
    private val uses: Set<Capability>,
) : Services {
    override fun <T : Any> find(service: HostService<T>): T? {
        val offered = environment.services[service.name] ?: return null
        val isGranted = isGranted(offered)
        if (!isGranted) deny(offered)
        return offered.instanceAs(service).takeIf { isGranted }
    }

    private fun deny(offered: Offered<*>) {
        val capability = offered.service.capability
        val _ = environment.serviceEvents.emit {
            ServiceEvent.Denied(
                host = environment.identity,
                addon = id,
                service = offered.name,
                capability = capability,
            )
        }
        environment.hostMeters.denied(offered.name)
        environment.log.serviceDenied(id = id, service = offered.name, capability = capability.name)
    }

    private fun isGranted(offered: Offered<*>): Boolean {
        val capability = offered.service.capability
        if (capability !in uses) return false
        return isolated { environment.grants.grants(id, capability) }.getOrDefault(false)
    }

    override fun toString(): String = "Services($id)"
}
