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

package com.davils.kaddon.process.server.internal

import com.davils.kaddon.archive.Archive
import com.davils.kaddon.archive.verification.ArchiveVerifier
import com.davils.kaddon.archive.verification.Verification
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kaddon.process.server.ClientAddresses
import com.davils.kaddon.process.server.ClientCommand
import com.davils.knot.process.Command
import com.davils.knot.process.ProcessLauncher
import com.davils.knot.process.ProcessResult
import com.davils.knot.process.RunningProcess
import com.davils.kore.core.outcome.Outcome

private const val MISSING: String = "A process isolation without it is never built"

internal val MISSING_LAUNCHER: ProcessLauncher = object : ProcessLauncher {
    override suspend fun run(command: Command): ProcessResult = error(MISSING)

    override suspend fun start(command: Command): RunningProcess = error(MISSING)
}

internal val MISSING_COMMAND: ClientCommand = ClientCommand { _ -> error(MISSING) }

internal val MISSING_ADDRESSES: ClientAddresses = ClientAddresses { _ -> error(MISSING) }

internal val MISSING_VERIFIER: ArchiveVerifier = object : ArchiveVerifier {
    override suspend fun verify(archive: Archive): Outcome<Verification, VerificationFailure> =
        Outcome.Failure(VerificationFailure.Unsigned)
}
