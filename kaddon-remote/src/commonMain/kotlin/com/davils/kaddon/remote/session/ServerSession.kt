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

package com.davils.kaddon.remote.session

import com.davils.kaddon.core.Host
import com.davils.kaddon.core.health.HealthStatus
import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.Protocol
import com.davils.kaddon.remote.ProtocolFailure
import com.davils.kaddon.remote.Role
import com.davils.kaddon.remote.channel.NotificationChannel
import com.davils.kaddon.remote.channel.RemoteChannel
import com.davils.kaddon.remote.internal.Answer
import com.davils.kaddon.remote.internal.Broadcast
import com.davils.kaddon.remote.internal.Engine
import com.davils.kaddon.remote.internal.Exchange
import com.davils.kaddon.remote.internal.LogGate
import com.davils.kaddon.remote.internal.Notifications
import com.davils.kaddon.remote.internal.Offer
import com.davils.kaddon.remote.internal.Pending
import com.davils.kaddon.remote.internal.Signal
import com.davils.kaddon.remote.internal.completed
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Call
import com.davils.kaddon.remote.message.Fault
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.HealthReply
import com.davils.kaddon.remote.message.Hello
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.Notify
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.message.Reply
import com.davils.kaddon.remote.message.Settings
import com.davils.kaddon.remote.message.Start
import com.davils.kaddon.remote.message.Started
import com.davils.kaddon.remote.message.Stop
import com.davils.kaddon.remote.message.Stopped
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.version.SemanticVersion
import com.davils.krypt.core.ConstantTime
import com.davils.krypt.core.algorithm.DigestAlgorithm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.bytestring.ByteString

/**
 * The side of the server of a session with an addon process, made by [serverSession].
 *
 * The server waits for the `Hello` of the addon process with [accept], sends it the archive with [load], its settings
 * with [configure] and starts it with [start]. It then calls the channels of the addon with [call], collects its
 * notifications with [notifications] and its log records with [logs], checks its health with [health], stops it with
 * [stop] and ends the session with [close].
 *
 * Everything the addon process sends is treated as hostile. A frame is refused before its bytes are allocated when it
 * announces more than [Limits.MAX_FRAME_BYTES]; every message is decoded strictly by
 * [com.davils.kaddon.remote.message.MessageCodec]. A message the server never takes, such as a `Load`, anything but
 * `Hello` and `Bye` before the handshake, a second `Hello` and a `Started` or `Stopped` nobody waits for close the
 * session with `Bye` [ByeReason.Violation]. A reply whose id answers no call or health check that waits, as
 * [com.davils.kaddon.remote.CorrelationProblem.Unknown], `Duplicate` or `Late`, is handled by
 * [SessionOptions.replies]. Ids are given out in increasing order from 1. At most [SessionOptions.maxInFlight] calls
 * and health checks wait at once; one more fails with [CallFailure.Busy] at once. A `Fault` carries a code of a
 * closed set; no text of the addon process reaches a failure, an event or a log record of the session.
 *
 * Timeouts run on the dispatcher of the host, so a test runs them in virtual time. The session publishes
 * [com.davils.kaddon.remote.RemoteEvent] on the event bus of the host, counts frames, bytes, calls, faults, violations
 * and drops in the meter registry of the host, under `kaddon.remote.*`, and reads its connection in the scope of the
 * host: when that scope ends, the session closes as [ByeReason.Disconnected].
 *
 * Thread-safe.
 *
 * @property options the options of the session.
 * @since 1.0.0
 */
public class ServerSession internal constructor(
    host: Host,
    connection: Connection,
    public val options: SessionOptions,
) {
    private val hello: CompletableDeferred<Outcome<Hello, ProtocolFailure>> = CompletableDeferred()
    private val pending: Pending = Pending(options.maxInFlight)
    private val started: Signal = Signal()
    private val stopped: Signal = Signal()
    private val channels: Notifications = Notifications(options.notificationBuffer)
    private val gate: LogGate = LogGate(rate = options.logRate, timeSource = host.timeSource)
    private val records: Broadcast<Log> = Broadcast(
        capacity = options.notificationBuffer,
        overflow = BufferOverflow.DROP_OLDEST,
    )
    private val engine: Engine = Engine(
        host = host,
        connection = connection,
        role = Role.Server,
        options = options,
        receiver = ::receive,
        ended = ::ended,
    )
    private val exchange: Exchange = Exchange(engine = engine, pending = pending)

    /**
     * The state of the session.
     *
     * @since 1.0.0
     */
    public val state: StateFlow<SessionState> = engine.state

    /**
     * The log records of the addon process, at most [SessionOptions.logRate] per second; every further record of the
     * same second is dropped and counted.
     *
     * A collector takes part from the moment it starts to collect, before its first suspension, and receives every
     * record the session takes from then on, in the order the addon process sent them. Each collector buffers at most
     * [SessionOptions.notificationBuffer] records; when one more arrives for a collector that fell behind, its oldest
     * buffered record is dropped, and only then. When the session closes, a collection first receives every record
     * the session took before the close and still buffers for it, then ends; the end itself is never dropped. A
     * collection that starts after the close ends at once.
     *
     * Every text of a record comes from the addon process: show it only through `SafeText` of Kore.
     *
     * @since 1.0.0
     */
    public val logs: Flow<Log> = records.flow

    init {
        engine.start()
    }

    /**
     * Waits for the `Hello` of the addon process within [Timeouts.handshake] and checks it: the protocol must be
     * exactly [Protocol.VERSION] and the token must equal [token], compared in constant time with `ConstantTime` of
     * krypt. On success the server answers `Ready` with [Protocol.VERSION] and [version] and the session is open.
     * Otherwise the server answers `Bye` with [ByeReason.Unsupported], [ByeReason.Unauthorized] or
     * [ByeReason.TimedOut], publishes [com.davils.kaddon.remote.RemoteEvent.Refused] and closes the session. Call it
     * once.
     *
     * @param token the one-time token the server gave the addon process, such as 32 bytes of `SecureEntropy` of Kore.
     * @param version the version the server announces, such as the version of the application.
     * @return nothing, or [ProtocolFailure.UnsupportedProtocol], [ProtocolFailure.Unauthorized],
     *   [ProtocolFailure.TimedOut] or [ProtocolFailure.Closed] when the session closed before.
     * @since 1.0.0
     */
    public suspend fun accept(token: ByteString, version: SemanticVersion): Outcome<Unit, ProtocolFailure> {
        val received = withTimeoutOrNull(options.timeouts.handshake) { hello.await() }
            ?: return refused(ProtocolFailure.TimedOut, ByeReason.TimedOut)
        return received.flatMap { message -> admitted(message = message, token = token, version = version) }
    }

    /**
     * Sends [archive] in parts of at most [Limits.MAX_PART_BYTES], each with the SHA-256 digest of the whole archive,
     * which the addon process checks once it has every part.
     *
     * @param archive the bytes of the archive, which the server verified before.
     * @return nothing, or [CallFailure.TooLarge] if the archive is empty or larger than [SessionOptions.archiveBytes],
     *   [CallFailure.NotOpen] or [CallFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun load(archive: ByteString): Outcome<Unit, CallFailure> {
        if (archive.size !in 1..options.archiveBytes) return Outcome.Failure(CallFailure.TooLarge)
        val digest = options.crypto.digests.digest(data = archive, algorithm = DigestAlgorithm.Sha256)
        val total = (archive.size + Limits.MAX_PART_BYTES - 1) / Limits.MAX_PART_BYTES
        var refusal: CallFailure? = null
        var part = 0
        while (refusal == null && part < total) {
            val from = part * Limits.MAX_PART_BYTES
            val until = minOf(a = from + Limits.MAX_PART_BYTES, b = archive.size)
            val bytes = archive.substring(startIndex = from, endIndex = until)
            refusal = engine.send(Load(part = part, total = total, digest = digest, bytes = bytes))
            part += 1
        }
        return completed(refusal)
    }

    /**
     * Sends the settings of the addon, once, after the archive.
     *
     * @param settings the settings by key; a setting may be a secret and is never shown.
     * @return nothing, or [CallFailure.NotOpen] or [CallFailure.Closed].
     * @throws IllegalArgumentException if the settings break the limits of
     *   [com.davils.kaddon.remote.message.Settings].
     * @since 1.0.0
     */
    public suspend fun configure(settings: Map<String, String>): Outcome<Unit, CallFailure> =
        completed(engine.send(Settings(settings)))

    /**
     * Asks the addon process to start its addon, once, after the settings, and waits for `Started` within
     * [Timeouts.start].
     *
     * @return nothing, or [CallFailure.TimedOut], [CallFailure.NotOpen] or [CallFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun start(): Outcome<Unit, CallFailure> =
        exchange.lifecycle(request = Start, signal = started, timeout = options.timeouts.start)

    /**
     * Asks the addon process to stop its addon, once, after it started, and waits for `Stopped` within
     * [Timeouts.stop].
     *
     * @return nothing, or [CallFailure.TimedOut], [CallFailure.NotOpen] or [CallFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun stop(): Outcome<Unit, CallFailure> =
        exchange.lifecycle(request = Stop, signal = stopped, timeout = options.timeouts.stop)

    /**
     * Asks for the health of the addon and waits for the answer within [Timeouts.health].
     *
     * @return the health, or [CallFailure.Faulted], [CallFailure.Busy], [CallFailure.TimedOut],
     *   [CallFailure.NotOpen] or [CallFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun health(): Outcome<HealthStatus, CallFailure> = exchange.health(options.timeouts.health)

    /**
     * Calls [channel] with [request] and waits for the answer within [Timeouts.call].
     *
     * The request is encoded by the codec of the channel in the coroutine of the caller; an exception of the codec
     * reaches the caller. A reply that comes after the timeout or after the caller was cancelled is a late reply.
     *
     * @param Req the type of the requests of the channel.
     * @param Res the type of the responses of the channel.
     * @param channel the channel.
     * @param request the request.
     * @return the response, or [CallFailure.Faulted] with the code of the addon process, [CallFailure.Malformed] if
     *   the codec refused the response, [CallFailure.TooLarge] if the request is larger than
     *   [Limits.MAX_PAYLOAD_BYTES], [CallFailure.Busy], [CallFailure.TimedOut], [CallFailure.NotOpen] or
     *   [CallFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun <Req, Res> call(channel: RemoteChannel<Req, Res>, request: Req): Outcome<Res, CallFailure> {
        val payload = channel.request.encode(request)
        if (payload.size > Limits.MAX_PAYLOAD_BYTES) return exchange.counted(Outcome.Failure(CallFailure.TooLarge))
        return exchange.call(channel = channel, payload = payload, timeout = options.timeouts.call)
    }

    /**
     * Returns the notifications of [channel]; one the codec of the channel refuses is dropped and counted.
     *
     * A collector takes part from the moment it starts to collect, before its first suspension, and receives every
     * notification of [channel] the session takes from then on, in the order the addon process sent them. Each
     * collector buffers at most [SessionOptions.notificationBuffer] notifications; when one more arrives for a
     * collector whose buffer is full, that collector loses this newest notification, which is counted, and
     * [SessionOptions.overflow] decides whether the session stays open or closes. Other collectors still receive it.
     * When the session closes, a collection first receives every notification the session took before the close and
     * still buffers for it, then ends; the end itself is never dropped. A collection that starts after the close ends
     * at once.
     *
     * @param T the type of the notifications of the channel.
     * @param channel the channel.
     * @return the notifications.
     * @since 1.0.0
     */
    public fun <T> notifications(channel: NotificationChannel<T>): Flow<T> {
        val payloads = channels.flowOf(channel.name)
        return payloads.mapNotNull { payload -> decoded(channel, payload) }
    }

    /**
     * Ends the session: sends `Bye` with [reason], waiting at most [Limits.BYE_TIMEOUT], and closes the connection.
     * Every wait of the session ends with [CallFailure.Closed]. A second call does nothing.
     *
     * @param reason why; [ByeReason.Requested] by default.
     * @since 1.0.0
     */
    public suspend fun close(reason: ByeReason = ByeReason.Requested) {
        engine.close(reason = reason, isRemote = false)
    }

    /**
     * Shows the state.
     *
     * @return the session as text.
     * @since 1.0.0
     */
    override fun toString(): String = "ServerSession(state=${state.value})"

    private suspend fun receive(message: Message) {
        if (state.value == SessionState.Opening) return opening(message)
        when (message) {
            is Started -> signalled(started, message)
            is Stopped -> signalled(stopped, message)
            is HealthReply -> answered(message.id, message)
            is Reply -> answered(message.id, message)
            is Fault -> faulted(message)
            is Notify -> notified(message)
            is Log -> logged(message)
            is Bye -> engine.close(reason = message.reason, isRemote = true)
            is Hello, is Ready, is Load, is Settings, Start, Stop, is Health, is Call -> unexpected(message)
        }
    }

    private suspend fun unexpected(message: Message) {
        engine.violate(ProtocolFailure.Unexpected(message.type))
    }

    private suspend fun opening(message: Message) {
        if (message is Bye) return engine.close(reason = message.reason, isRemote = true)
        val isFirstHello = message is Hello && hello.complete(Outcome.Success(message))
        if (!isFirstHello) engine.violate(ProtocolFailure.Unexpected(message.type))
    }

    private suspend fun signalled(signal: Signal, message: Message) {
        val isAnswer = signal.requested.value && signal.answer.complete(Answer.Received(message))
        if (!isAnswer) engine.violate(ProtocolFailure.Unexpected(message.type))
    }

    private suspend fun faulted(fault: Fault) {
        engine.meters.faulted(fault.code.name)
        answered(fault.id, fault)
    }

    private suspend fun answered(id: Long, message: Message) {
        val stray = pending.settle(id, message) ?: return
        engine.violate(stray, options.replies)
    }

    private suspend fun notified(notify: Notify) {
        when (channels.offer(notify.channel, notify.payload)) {
            Offer.Delivered -> Unit
            Offer.Unrouted -> engine.meters.dropped(UNROUTED)
            Offer.Full -> overflowed(notify)
        }
    }

    private suspend fun overflowed(notify: Notify) {
        engine.meters.dropped(OVERFLOW)
        engine.violate(ProtocolFailure.Overflow(notify.channel), options.overflow)
    }

    private fun logged(log: Log) {
        if (!gate.admit()) return engine.meters.dropped(LOG)
        val _ = records.offer(log)
    }

    private fun <T> decoded(channel: NotificationChannel<T>, payload: ByteString): T? {
        val decoded = channel.codec.decode(payload)
        if (decoded is Outcome.Success) return decoded.value
        engine.meters.dropped(MALFORMED)
        return null
    }

    private suspend fun admitted(
        message: Hello,
        token: ByteString,
        version: SemanticVersion,
    ): Outcome<Unit, ProtocolFailure> {
        val refusal = refusalOf(message = message, token = token)
        if (refusal != null) return refused(failure = refusal.first, reason = refusal.second)
        engine.open()
        val sent = engine.send(Ready(protocol = Protocol.VERSION, version = version))
        return completed(sent?.let { ProtocolFailure.Closed(engine.reason) })
    }

    private fun ended(reason: ByeReason) {
        val _ = hello.complete(Outcome.Failure(ProtocolFailure.Closed(reason)))
        pending.end(reason)
        val _ = started.answer.complete(Answer.Ended(reason))
        val _ = stopped.answer.complete(Answer.Ended(reason))
        records.end()
        channels.end()
    }

    private suspend fun refused(failure: ProtocolFailure, reason: ByeReason): Outcome<Nothing, ProtocolFailure> {
        engine.refuse(failure, reason)
        return Outcome.Failure(failure)
    }

    private companion object {
        private const val UNROUTED: String = "unrouted"
        private const val OVERFLOW: String = "overflow"
        private const val LOG: String = "log"
        private const val MALFORMED: String = "malformed"

        private fun refusalOf(message: Hello, token: ByteString): Pair<ProtocolFailure, ByeReason>? {
            val isAuthorized = ConstantTime.equals(first = token, second = message.token)
            val isSupported = message.protocol == Protocol.VERSION
            val unsupported = ProtocolFailure.UnsupportedProtocol(message.protocol) to ByeReason.Unsupported
            val unauthorized = ProtocolFailure.Unauthorized to ByeReason.Unauthorized
            return unsupported.takeUnless { isSupported } ?: unauthorized.takeUnless { isAuthorized }
        }
    }
}
