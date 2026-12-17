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

package com.davils.kaddon.process.server.fixture

import com.davils.knot.process.Command
import com.davils.knot.process.ProcessLauncher
import com.davils.knot.process.ProcessResult
import com.davils.knot.process.RunningProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList

internal class FakeLauncher(private val scope: CoroutineScope, private val scripts: List<ClientScript>) :
    ProcessLauncher {
    val processes: MutableList<FakeProcess> = CopyOnWriteArrayList()

    override suspend fun run(command: Command): ProcessResult = error("Not used")

    override suspend fun start(command: Command): RunningProcess {
        val process = FakeProcess(command)
        val script = scripts[minOf(a = processes.size, b = scripts.lastIndex)]
        processes += process
        val running = scope.launch { script.run(process) }
        scope.launch {
            val _ = process.await()
            running.cancel()
        }
        return process
    }
}
