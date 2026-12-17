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

package com.davils.kaddon.remote.fixture

import com.davils.kaddon.core.Host
import com.davils.kaddon.remote.RemoteEvent
import com.davils.kaddon.remote.session.ClientSession
import com.davils.kaddon.remote.session.ServerSession
import com.davils.kaddon.remote.session.SessionOptionsBuilder
import com.davils.kaddon.remote.session.clientSession
import com.davils.kaddon.remote.session.serverSession
import com.davils.kaddon.testing.RecordingLogger
import com.davils.kaddon.testing.recorderOf
import com.davils.kaddon.testing.testHost
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.meterRegistry
import com.davils.konfetti.testing.EventRecorder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.withContext

internal class Bench(
    val host: Host,
    val registry: MeterRegistry,
    val events: EventRecorder<RemoteEvent>,
    val logger: RecordingLogger,
    val scheduler: TestCoroutineScheduler,
) {
    fun settle() {
        scheduler.runCurrent()
    }

    fun serverSide(connection: MemoryConnection, block: SessionOptionsBuilder.() -> Unit = {}): ServerSession =
        serverSession(host = host, connection = connection) {
            logger = this@Bench.logger
            block()
        }

    fun clientSide(connection: MemoryConnection, block: SessionOptionsBuilder.() -> Unit = {}): ClientSession =
        clientSession(host = host, connection = connection) {
            logger = this@Bench.logger
            block()
        }

    fun pair(
        serverOptions: SessionOptionsBuilder.() -> Unit = {},
        clientOptions: SessionOptionsBuilder.() -> Unit = {},
    ): Sessions {
        val (near, far) = connectionPair()
        return Sessions(server = serverSide(near, serverOptions), client = clientSide(far, clientOptions))
    }

    fun serverWithPeer(block: SessionOptionsBuilder.() -> Unit = {}): Pair<ServerSession, RawPeer> {
        val (near, far) = connectionPair()
        return serverSide(near, block) to RawPeer(far)
    }

    fun clientWithPeer(block: SessionOptionsBuilder.() -> Unit = {}): Pair<ClientSession, RawPeer> {
        val (near, far) = connectionPair()
        return clientSide(far, block) to RawPeer(near)
    }
}

internal suspend fun bench(scheduler: TestCoroutineScheduler, block: suspend Bench.() -> Unit) {
    val scope = CoroutineScope(currentCoroutineContext().minusKey(Job) + SupervisorJob())
    try {
        val registry = meterRegistry()
        val host = testHost(scope) {
            telemetry {
                meters = registry
                timeSource = scheduler.timeSource
            }
        }
        val events = recorderOf(scope, host.events, RemoteEvent.TOPIC)
        val bench = Bench(
            host = host,
            registry = registry,
            events = events,
            logger = RecordingLogger(),
            scheduler = scheduler,
        )
        bench.block()
    } finally {
        scope.cancel()
    }
}

internal suspend fun onThreads(
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    block: suspend CoroutineScope.() -> Unit,
) {
    withContext(dispatcher, block)
}
