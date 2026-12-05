package io.rudione.chatone.util.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

suspend fun NetworkMonitor.recoverSocket(
    onFailure: (Exception) -> Unit,
    connect: suspend (SocketPulse) -> Unit
) = recoverSocket(onFailure, TimeSource.Monotonic, connect)

internal suspend fun NetworkMonitor.recoverSocket(
    onFailure: (Exception) -> Unit,
    clock: TimeSource,
    connect: suspend (SocketPulse) -> Unit
) = coroutineScope {
    val lost = Channel<Unit>(Channel.CONFLATED)
    val shifts = Channel<Unit>(Channel.CONFLATED)
    val observer = launch {
        signals().collect { signal ->
            when (signal) {
                NetworkSignal.Lost -> lost.trySend(Unit)
                NetworkSignal.Shifted -> shifts.trySend(Unit)
            }
        }
    }
    var retryDelay = FIRST_RETRY_MS
    try {
        while (isActive) {
            status.first { it.available != false }
            lost.drain()
            shifts.drain()
            val beganAt = clock.markNow()
            try {
                when (runSession(SocketPulse(clock), lost, shifts, connect)) {
                    SessionEnd.Closed -> Unit
                    SessionEnd.Interrupted -> {
                        retryDelay = FIRST_RETRY_MS
                        continue
                    }
                    SessionEnd.Unresponsive -> {
                        onFailure(SocketUnresponsiveException())
                        retryDelay = FIRST_RETRY_MS
                        continue
                    }
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                onFailure(e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure(e)
            }
            if (beganAt.elapsedNow() >= HEALTHY_SESSION) retryDelay = FIRST_RETRY_MS
            if (status.value.available != false) {
                val signalled = withTimeoutOrNull(retryDelay + Random.nextLong(0, 500)) {
                    select {
                        lost.onReceive { }
                        shifts.onReceive { }
                    }
                } != null
                retryDelay = if (signalled) FIRST_RETRY_MS else (retryDelay * 2).coerceAtMost(MAX_RETRY_MS)
            }
        }
    } finally {
        observer.cancel()
        lost.close()
        shifts.close()
    }
}

private enum class SessionEnd { Closed, Interrupted, Unresponsive }

private suspend fun runSession(
    pulse: SocketPulse,
    lost: ReceiveChannel<Unit>,
    shifts: ReceiveChannel<Unit>,
    connect: suspend (SocketPulse) -> Unit
): SessionEnd = supervisorScope {
    val connection = async { connect(pulse) }
    val prober = async { pulse.awaitFailedProbe(shifts) }
    try {
        select {
            connection.onAwait { SessionEnd.Closed }
            lost.onReceive { SessionEnd.Interrupted }
            prober.onAwait { it }
        }
    } finally {
        prober.cancel()
        connection.cancelAndJoin()
    }
}

private suspend fun SocketPulse.awaitFailedProbe(shifts: ReceiveChannel<Unit>): SessionEnd {
    while (true) {
        shifts.receive()
        when (probe(PROBE_SLACK_MS)) {
            Probe.Alive -> Unit
            Probe.Silent -> return SessionEnd.Unresponsive
            Probe.Unarmed -> return SessionEnd.Interrupted
        }
    }
}

private fun ReceiveChannel<Unit>.drain() {
    while (tryReceive().isSuccess) Unit
}

internal class SocketUnresponsiveException : Exception("socket stayed silent after a network change")

private const val FIRST_RETRY_MS = 2_000L
private const val MAX_RETRY_MS = 30_000L
private const val PROBE_SLACK_MS = 5_000L
private val HEALTHY_SESSION = 30.seconds
