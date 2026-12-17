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

package com.davils.kaddon.remote.internal

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.channel.CodecFailure
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.message.FaultCode
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.fold
import kotlinx.io.bytestring.ByteString

internal class Served<Req, Res>(
    private val channel: RemoteChannel<Req, Res>,
    private val handler: suspend (Req) -> Res,
) : Handler {
    override suspend fun answer(payload: ByteString): Outcome<ByteString, FaultCode> {
        val decoded = attempted { channel.request.decode(payload) }
        val request = decoded.getOrElse { Outcome.Failure(CodecFailure.Malformed) }
        return request.fold(onSuccess = { value -> responded(value) }, onFailure = { MALFORMED })
    }

    private suspend fun responded(request: Req): Outcome<ByteString, FaultCode> {
        val encoded = attempted { channel.response.encode(handler(request)) }
        return encoded.fold(onSuccess = ::bounded, onFailure = { FAILED })
    }

    private companion object {
        private val MALFORMED: Outcome<Nothing, FaultCode> = Outcome.Failure(FaultCode.Malformed)
        private val FAILED: Outcome<Nothing, FaultCode> = Outcome.Failure(FaultCode.Failed)

        private fun bounded(bytes: ByteString): Outcome<ByteString, FaultCode> {
            if (bytes.size > Limits.MAX_PAYLOAD_BYTES) return Outcome.Failure(FaultCode.TooLarge)
            return Outcome.Success(bytes)
        }
    }
}
