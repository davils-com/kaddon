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

import com.davils.kaddon.remote.channel.CodecFailure
import com.davils.kaddon.remote.channel.RemoteCodec
import com.davils.kore.core.outcome.Outcome
import kotlinx.io.bytestring.ByteString

internal class ThrowingCodec : RemoteCodec<ByteString> {
    override fun encode(value: ByteString): ByteString = value

    override fun decode(bytes: ByteString): Outcome<ByteString, CodecFailure> = error("The codec broke")
}
