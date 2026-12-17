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
import com.davils.knot.process.ProcessOutput
import com.davils.knot.process.ProcessResult
import com.davils.knot.process.ProcessStream
import com.davils.knot.process.RunningProcess
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.io.bytestring.ByteString
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration

internal const val TERMINATED: Int = 137

internal class FakeProcess(override val command: Command) : RunningProcess {
    private val result: CompletableDeferred<ProcessResult> = CompletableDeferred()

    val terminations: AtomicInteger = AtomicInteger()

    val isAlive: Boolean get() = !result.isCompleted

    override val output: Flow<ProcessOutput> = flow {
        emit(ProcessOutput(stream = ProcessStream.Output, bytes = ByteString(1, 2, 3)))
        emit(ProcessOutput(stream = ProcessStream.Error, bytes = ByteString(4, 5)))
        val _ = result.await()
    }

    override suspend fun await(): ProcessResult = result.await()

    override suspend fun terminate() {
        terminations.incrementAndGet()
        exit(TERMINATED)
    }

    fun exit(code: Int) {
        val exited = ProcessResult.Exited(
            exitCode = code,
            output = ByteString(),
            error = ByteString(),
            elapsed = Duration.ZERO,
        )
        val _ = result.complete(exited)
    }

    fun timeOut() {
        val timedOut = ProcessResult.TimedOut(output = ByteString(), error = ByteString(), elapsed = Duration.ZERO)
        val _ = result.complete(timedOut)
    }

    fun variable(name: String): String? = command.environment.variable(name)
}
