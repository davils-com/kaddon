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
import com.davils.kaddon.remote.internal.Assembly
import com.davils.kaddon.remote.internal.ClientPhase
import com.davils.kaddon.remote.internal.Engine
import com.davils.kaddon.remote.internal.Responder
import com.davils.kaddon.remote.internal.Served
import com.davils.kaddon.remote.internal.completed
import com.davils.kaddon.remote.message.Bye
import com.davils.kaddon.remote.message.ByeReason
import com.davils.kaddon.remote.message.Call
import com.davils.kaddon.remote.message.Fault
import com.davils.kaddon.remote.message.FaultCode
import com.davils.kaddon.remote.message.Health
import com.davils.kaddon.remote.message.HealthReply
import com.davils.kaddon.remote.message.Hello
import com.davils.kaddon.remote.message.Load
import com.davils.kaddon.remote.message.Log
import com.davils.kaddon.remote.message.Message
import com.davils.kaddon.remote.message.MessageType
import com.davils.kaddon.remote.message.Notify
import com.davils.kaddon.remote.message.Ready
import com.davils.kaddon.remote.message.Reply
import com.davils.kaddon.remote.message.Settings
import com.davils.kaddon.remote.message.Start
import com.davils.kaddon.remote.message.Started
import com.davils.kaddon.remote.message.Stop
import com.davils.kaddon.remote.message.Stopped
import com.davils.kore.core.outcome.Outcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.bytestring.ByteString

/**
 * The side of the client of a session in an addon process, made by [clientSession].
 *
 * The client opens the session with [hello], receives the archive with [archive] and the settings with [settings],
 * waits for the request to start with [awaitStart], answers it with [started] once its addon runs, serves the channels
 * it declared with [serve] and answers health checks with the probe of [health]. It publishes notifications with
 * [notify], hands log records to the server with [log], waits for the request to stop with [awaitStop], answers it with
 * [stopped] and ends with [close] or when the server sends `Bye`.
 *
 * The client takes the messages of its server in a strict order: `Ready` only after its `Hello`, then the parts of the
 * archive in order, the settings once, `Start` once and `Stop` once after [started]; `Health` and `Call` at any time
 * after `Ready`. Anything else closes the session with `Bye` [ByeReason.Violation], as does a call whose id is not
 * greater than the id of the call before. The parts of the archive must come in order without gaps or duplicates,
 * all name the same total and digest, stay within [SessionOptions.archiveBytes] and match the SHA-256 digest at the
 * end; otherwise [archive] fails with [ProtocolFailure.Archive] and the session closes. A call before [started] or
 * after `Stop` is answered with [FaultCode.Unavailable], one for a channel nobody serves with
 * [FaultCode.UnknownChannel]; at most [SessionOptions.maxInFlight] calls and health checks run at once, every further
 * one is answered with [FaultCode.Busy]. Handlers and probes run in the scope of the host; their exceptions become
 * [FaultCode.Failed] and never cross the connection.
 *
 * Thread-safe.
 *
 * @property options the options of the session.
 * @since 1.0.0
 */
public class ClientSession internal constructor(
    host: Host,
    connection: Connection,
    public val options: SessionOptions,
) {
    private val phase: MutableStateFlow<ClientPhase> = MutableStateFlow(ClientPhase.Greeting)
    private val ready: CompletableDeferred<Outcome<Ready, ProtocolFailure>> = CompletableDeferred()
    private val received: CompletableDeferred<Outcome<ReceivedArchive, ProtocolFailure>> = CompletableDeferred()
    private val configured: CompletableDeferred<Outcome<Map<String, String>, ProtocolFailure>> = CompletableDeferred()
    private val starting: CompletableDeferred<Outcome<Unit, ProtocolFailure>> = CompletableDeferred()
    private val stopping: CompletableDeferred<Outcome<Unit, ProtocolFailure>> = CompletableDeferred()
    private val assembly: Assembly = Assembly(maxBytes = options.archiveBytes, crypto = options.crypto)
    private val engine: Engine = Engine(
        host = host,
        connection = connection,
        role = Role.Client,
        options = options,
        receiver = ::receive,
        ended = ::ended,
    )
    private val responder: Responder = Responder(
        engine = engine,
        scope = host.scope,
        phase = phase,
        maxInFlight = options.maxInFlight,
    )

    /**
     * The state of the session.
     *
     * @since 1.0.0
     */
    public val state: StateFlow<SessionState> = engine.state

    init {
        engine.start()
    }

    /**
     * Opens the session: sends `Hello` with [Protocol.VERSION] and [token] and waits for the `Ready` of the server
     * within [Timeouts.handshake]. A `Ready` that names another version is answered with `Bye` [ByeReason.Unsupported];
     * no answer in time with `Bye` [ByeReason.TimedOut]. Call it once.
     *
     * @param token the one-time token the server gave the addon process, from 1 to [Limits.MAX_TOKEN_BYTES] bytes.
     * @return the `Ready` of the server, or [ProtocolFailure.UnsupportedProtocol], [ProtocolFailure.TimedOut],
     *   [ProtocolFailure.Unexpected] on a second call, or [ProtocolFailure.Closed] with the reason of the server, such
     *   as [ByeReason.Unauthorized].
     * @throws IllegalArgumentException if [token] is empty or too long.
     * @since 1.0.0
     */
    public suspend fun hello(token: ByteString): Outcome<Ready, ProtocolFailure> {
        val message = Hello(protocol = Protocol.VERSION, token = token)
        val isFirst = phase.compareAndSet(expect = ClientPhase.Greeting, update = ClientPhase.Waiting)
        if (!isFirst) return Outcome.Failure(ProtocolFailure.Unexpected(message.type))
        return greeted(message)
    }

    /**
     * Waits until every part of the archive arrived and matched its digest.
     *
     * @return the archive, or [ProtocolFailure.Archive] or [ProtocolFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun archive(): Outcome<ReceivedArchive, ProtocolFailure> = received.await()

    /**
     * Waits for the settings of the addon.
     *
     * @return the settings by key, which may hold secrets, or [ProtocolFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun settings(): Outcome<Map<String, String>, ProtocolFailure> = configured.await()

    /**
     * Waits for the request of the server to start the addon.
     *
     * @return nothing, or [ProtocolFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun awaitStart(): Outcome<Unit, ProtocolFailure> = starting.await()

    /**
     * Tells the server that the addon started; from now on the channels are served.
     *
     * @return nothing, or [CallFailure.Closed].
     * @throws IllegalStateException if the server did not ask to start, or [started] was called before.
     * @since 1.0.0
     */
    public suspend fun started(): Outcome<Unit, CallFailure> {
        val isStarting = phase.compareAndSet(expect = ClientPhase.Starting, update = ClientPhase.Running)
        check(isStarting) { "The server did not ask to start" }
        return completed(engine.send(Started))
    }

    /**
     * Waits for the request of the server to stop the addon; from then on calls are answered with
     * [FaultCode.Unavailable].
     *
     * @return nothing, or [ProtocolFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun awaitStop(): Outcome<Unit, ProtocolFailure> = stopping.await()

    /**
     * Tells the server that the addon stopped.
     *
     * @return nothing, or [CallFailure.Closed].
     * @throws IllegalStateException if the server did not ask to stop, or [stopped] was called before.
     * @since 1.0.0
     */
    public suspend fun stopped(): Outcome<Unit, CallFailure> {
        val isStopping = phase.compareAndSet(expect = ClientPhase.Stopping, update = ClientPhase.Stopped)
        check(isStopping) { "The server did not ask to stop" }
        return completed(engine.send(Stopped))
    }

    /**
     * Serves [channel] with [handler], replacing a handler served before under the same name.
     *
     * The handler runs in the scope of the host for every call while the addon runs. A request the codec of the
     * channel refuses is answered with [FaultCode.Malformed], an exception of the handler or of the codec with
     * [FaultCode.Failed] and a response larger than [Limits.MAX_PAYLOAD_BYTES] with [FaultCode.TooLarge].
     *
     * @param Req the type of the requests of the channel.
     * @param Res the type of the responses of the channel.
     * @param channel the channel.
     * @param handler answers a request.
     * @since 1.0.0
     */
    public fun <Req, Res> serve(channel: RemoteChannel<Req, Res>, handler: suspend (Req) -> Res) {
        responder.serve(name = channel.name, handler = Served(channel, handler))
    }

    /**
     * Answers the health checks of the server with [probe], which runs in the scope of the host; an exception of the
     * probe is answered with [FaultCode.Failed]. Without a probe, a health check is answered with
     * [FaultCode.Unavailable].
     *
     * @param probe tells the health of the addon.
     * @since 1.0.0
     */
    public fun health(probe: suspend () -> HealthStatus) {
        responder.probe(probe)
    }

    /**
     * Publishes [value] on [channel].
     *
     * @param T the type of the notifications of the channel.
     * @param channel the channel.
     * @param value the notification, encoded by the codec of the channel; an exception of the codec reaches the
     *   caller.
     * @return nothing, or [CallFailure.TooLarge] if the notification is larger than [Limits.MAX_PAYLOAD_BYTES],
     *   [CallFailure.NotOpen] or [CallFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun <T> notify(channel: NotificationChannel<T>, value: T): Outcome<Unit, CallFailure> {
        val payload = channel.codec.encode(value)
        if (payload.size > Limits.MAX_PAYLOAD_BYTES) return Outcome.Failure(CallFailure.TooLarge)
        return completed(engine.send(Notify(channel = channel.name, payload = payload)))
    }

    /**
     * Hands [record] to the server, which takes a bounded number of records per second.
     *
     * @param record the record.
     * @return nothing, or [CallFailure.NotOpen] or [CallFailure.Closed].
     * @since 1.0.0
     */
    public suspend fun log(record: Log): Outcome<Unit, CallFailure> = completed(engine.send(record))

    /**
     * Ends the session: sends `Bye` with [reason], waiting at most [Limits.BYE_TIMEOUT], and closes the connection.
     * A second call does nothing.
     *
     * @param reason why; [ByeReason.Requested] by default, [ByeReason.Failed] when the addon did not start.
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
    override fun toString(): String = "ClientSession(state=${state.value})"

    private suspend fun receive(message: Message) {
        when (message) {
            is Bye -> engine.close(reason = message.reason, isRemote = true)
            is Ready -> readied(message)
            is Load -> loaded(message)
            is Settings -> advanced(message = message, signal = configured, value = message.values)
            Start -> advanced(message = message, signal = starting, value = Unit)
            Stop -> advanced(message = message, signal = stopping, value = Unit)
            is Health -> greetedOnly(message) { responder.probed(message) }
            is Call -> greetedOnly(message) { responder.called(message) }
            is Hello, Started, Stopped, is HealthReply, is Reply, is Fault, is Notify, is Log -> unexpected(message)
        }
    }

    private suspend fun greeted(message: Hello): Outcome<Ready, ProtocolFailure> {
        val refusal = engine.send(message)
        if (refusal != null) return Outcome.Failure(ProtocolFailure.Closed(engine.reason))
        return withTimeoutOrNull(options.timeouts.handshake) { ready.await() } ?: timedOut()
    }

    private suspend fun timedOut(): Outcome<Ready, ProtocolFailure> {
        engine.refuse(ProtocolFailure.TimedOut, ByeReason.TimedOut)
        return Outcome.Failure(ProtocolFailure.TimedOut)
    }

    private suspend fun unexpected(message: Message) {
        engine.violate(ProtocolFailure.Unexpected(message.type))
    }

    private suspend fun readied(message: Ready) {
        if (phase.value != ClientPhase.Waiting) return engine.violate(ProtocolFailure.Unexpected(message.type))
        if (message.protocol != Protocol.VERSION) {
            val failure = ProtocolFailure.UnsupportedProtocol(message.protocol)
            val _ = ready.complete(Outcome.Failure(failure))
            return engine.refuse(failure, ByeReason.Unsupported)
        }
        phase.value = ClientPhase.Loading
        engine.open()
        val _ = ready.complete(Outcome.Success(message))
    }

    private suspend fun loaded(load: Load) {
        if (phase.value != ClientPhase.Loading) return unexpected(load)
        when (val added = assembly.add(load)) {
            is Outcome.Success -> added.value?.let { archive -> assembled(archive) }
            is Outcome.Failure -> refusedArchive(ProtocolFailure.Archive(added.failure))
        }
    }

    private fun assembled(archive: ReceivedArchive) {
        phase.value = ClientPhase.Configuring
        val _ = received.complete(Outcome.Success(archive))
    }

    private suspend fun refusedArchive(failure: ProtocolFailure.Archive) {
        val _ = received.complete(Outcome.Failure(failure))
        engine.violate(failure)
    }

    private suspend fun <T> advanced(
        message: Message,
        signal: CompletableDeferred<Outcome<T, ProtocolFailure>>,
        value: T,
    ) {
        val step = STEPS.getValue(message.type)
        val isAdvanced = phase.compareAndSet(expect = step.first, update = step.second)
        if (!isAdvanced) return unexpected(message)
        val _ = signal.complete(Outcome.Success(value))
    }

    private suspend fun greetedOnly(message: Message, then: suspend () -> Unit) {
        if (phase.value < ClientPhase.Loading) return unexpected(message)
        then()
    }

    private fun ended(reason: ByeReason) {
        val failure = Outcome.Failure(ProtocolFailure.Closed(reason))
        val _ = ready.complete(failure)
        val _ = received.complete(failure)
        val _ = configured.complete(failure)
        val _ = starting.complete(failure)
        val _ = stopping.complete(failure)
    }

    private companion object {
        private val STEPS: Map<MessageType, Pair<ClientPhase, ClientPhase>> = mapOf(
            MessageType.Settings to (ClientPhase.Configuring to ClientPhase.Idle),
            MessageType.Start to (ClientPhase.Idle to ClientPhase.Starting),
            MessageType.Stop to (ClientPhase.Running to ClientPhase.Stopping),
        )
    }
}
