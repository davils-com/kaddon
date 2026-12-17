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

import com.davils.kaddon.core.Host
import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.RemoteEvent
import com.davils.kaddon.remote.Role
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.MessageCodec
import com.davils.kaddon.remote.message.MessageType
import com.davils.kaddon.remote.session.CallFailure
import com.davils.kaddon.remote.session.Connection
import com.davils.kaddon.remote.session.SessionOptions
import com.davils.kaddon.remote.session.SessionState
import com.davils.kaddon.remote.session.ViolationPolicy
import com.davils.konfetti.core.publish.Emitter
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.bytestring.ByteString

private val HANDSHAKE: Set<MessageType> = setOf(MessageType.Hello, MessageType.Ready, MessageType.Bye)

internal class Engine(
    host: Host,
    private val connection: Connection,
    private val role: Role,
    options: SessionOptions,
    private val receiver: suspend (Message) -> Unit,
    private val ended: (ByeReason) -> Unit,
) {
    private val scope: CoroutineScope = host.scope
    private val reading: CompletableJob = Job()
    private val current: MutableStateFlow<SessionState> = MutableStateFlow(SessionState.Opening)
    private val closing: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private val writing: Mutex = Mutex()
    private val emitter: Emitter<RemoteEvent> = Emitter(host.events, RemoteEvent.TOPIC)
    private val log: RemoteLog = RemoteLog(options.logger, role)

    val meters: RemoteMeters = RemoteMeters(registry = host.meters, host = host.identity.name, role = role)

    val state: StateFlow<SessionState> = current.asStateFlow()

    val closed: Flow<SessionState.Closed> = current.filterIsInstance<SessionState.Closed>()

    val reason: ByeReason get() = (current.value as? SessionState.Closed)?.reason ?: ByeReason.Disconnected

    fun start() {
        val reader = scope.launch { read() }
        reader.invokeOnCompletion { terminate(reason = ByeReason.Disconnected, isRemote = false) }
        reading.invokeOnCompletion { reader.cancel() }
    }

    fun open() {
        if (!current.compareAndSet(expect = SessionState.Opening, update = SessionState.Open)) return
        val _ = isolated { emitter.emit { RemoteEvent.Opened(role) } }
        log.opened()
    }

    suspend fun send(message: Message): CallFailure? {
        val refusal = refusalOf(message)
        if (refusal != null) return refusal
        return written(framed(MessageCodec.encode(message)))
    }

    suspend fun refuse(failure: ProtocolFailure, reason: ByeReason) {
        val _ = isolated { emitter.emit { RemoteEvent.Refused(role, failure) } }
        log.refused(failure)
        close(reason = reason, isRemote = false)
    }

    suspend fun violate(failure: ProtocolFailure, policy: ViolationPolicy = ViolationPolicy.Close) {
        val isClosing = policy == ViolationPolicy.Close
        meters.violated(kindOf(failure))
        val _ = isolated { emitter.emit { RemoteEvent.Violated(role, failure, isClosing) } }
        log.violated(failure, isClosing)
        if (isClosing) close(reason = ByeReason.Violation, isRemote = false)
    }

    suspend fun close(reason: ByeReason, isRemote: Boolean) {
        if (!closing.compareAndSet(expect = false, update = true)) return
        if (!isRemote) withContext(NonCancellable) { withTimeoutOrNull(Limits.BYE_TIMEOUT) { send(Bye(reason)) } }
        terminate(reason = reason, isRemote = isRemote)
    }

    private fun refusalOf(message: Message): CallFailure? = when (val now = current.value) {
        is SessionState.Closed -> CallFailure.Closed(now.reason)
        SessionState.Open -> null
        SessionState.Opening -> CallFailure.NotOpen.takeUnless { message.type in HANDSHAKE }
    }

    private suspend fun written(frame: ByteString): CallFailure? {
        val sent = writing.withLock { attempted { connection.send(frame) } }
        if (sent.isFailure) {
            terminate(reason = ByeReason.Disconnected, isRemote = true)
            return CallFailure.Closed(reason)
        }
        meters.sent(frame.size)
        return null
    }

    private fun terminate(reason: ByeReason, isRemote: Boolean) {
        val state = SessionState.Closed(reason = reason, isRemote = isRemote)
        if (!markClosed(state)) return
        val _ = isolated { connection.close() }
        ended(reason)
        val _ = isolated { emitter.emit { RemoteEvent.Closed(role = role, reason = reason, isRemote = isRemote) } }
        log.closed(reason, isRemote)
        reading.cancel()
    }

    private fun markClosed(state: SessionState.Closed): Boolean {
        while (true) {
            val now = current.value
            if (now is SessionState.Closed) return false
            if (current.compareAndSet(expect = now, update = state)) return true
        }
    }

    private suspend fun read() {
        val frames = FrameReader()
        while (true) {
            val chunk = attempted { connection.receive() }.getOrNull()
            if (chunk == null) return terminate(reason = ByeReason.Disconnected, isRemote = true)
            meters.received(chunk.size)
            val isReading = when (val outcome = frames.feed(chunk)) {
                is Outcome.Success -> dispatch(outcome.value)
                is Outcome.Failure -> violated(outcome.failure)
            }
            if (!isReading) return
        }
    }

    private suspend fun dispatch(frames: List<ByteString>): Boolean {
        for (frame in frames) {
            meters.receivedFrame()
            val decoded = MessageCodec.decode(frame)
            val isReading = when (decoded) {
                is Outcome.Success -> received(decoded.value)
                is Outcome.Failure -> violated(decoded.failure)
            }
            if (!isReading) return false
        }
        return true
    }

    private suspend fun received(message: Message): Boolean {
        receiver(message)
        return current.value !is SessionState.Closed
    }

    private suspend fun violated(failure: ProtocolFailure): Boolean {
        violate(failure)
        return false
    }

    private companion object {
        private const val CLASS_END: Char = '('

        private fun kindOf(failure: ProtocolFailure): String = failure.toString().substringBefore(CLASS_END)
    }
}
