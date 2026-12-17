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

package com.davils.kaddon.testing

import com.davils.kaddon.core.Host
import com.davils.kaddon.core.HostBuilder
import com.davils.kaddon.core.kaddon
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * Creates a host for a test, named [TestHosts.NAME] in version [TestHosts.VERSION] with the instance
 * [TestHosts.INSTANCE], and configured by [configure], which declares everything but the identity.
 *
 * ```
 * val logger = RecordingLogger()
 * val host = testHost(scope) {
 *     this.logger = logger
 *     install(Billing)
 * }
 * ```
 *
 * Pass the dispatcher of `runTest` as [dispatcher] to run the host in virtual time.
 *
 * @param scope the scope the host runs in.
 * @param dispatcher the dispatcher of the host and of its addons.
 * @param configure describes the host.
 * @return the host, not started yet.
 * @throws com.davils.kore.core.validation.report.ValidationException if the description of the host is invalid, also
 *   when [configure] declares an identity.
 * @since 1.0.0
 */
public fun testHost(
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    configure: HostBuilder.() -> Unit,
): Host = kaddon(scope = scope, dispatcher = dispatcher, instances = { TestHosts.INSTANCE }) {
    identity {
        name = TestHosts.NAME
        version = TestHosts.VERSION
    }
    configure()
}
