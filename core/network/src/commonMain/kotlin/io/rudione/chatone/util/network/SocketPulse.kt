package io.rudione.chatone.util.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.time.TimeSource

internal enum class Probe { Alive, Silent, Unarmed }

class SocketPulse internal constructor(clock: TimeSource) {
    private val origin = clock.markNow()
    private val frames = MutableStateFlow(0L)
    @Volatile private var heardAtMs = 0L
    @Volatile private var cadenceMs = 0L
    @Volatile private var ping: (suspend () -> Unit)? = null

    fun received() {
        heardAtMs = elapsedMs()
        frames.update { it + 1 }
    }

    fun expectFramesEvery(intervalMs: Long) {
        if (intervalMs > 0) cadenceMs = intervalMs
    }

    fun pingWith(send: suspend () -> Unit) {
        ping = send
    }

    internal suspend fun probe(slackMs: Long): Probe {
        val seen = frames.value
        val send = ping
        val cadence = cadenceMs
        val windowMs = when {
            send != null -> slackMs
            cadence > 0 -> (heardAtMs + cadence - elapsedMs()).coerceAtLeast(0) + slackMs
            else -> return Probe.Unarmed
        }
        val answered = try {
            withTimeoutOrNull(windowMs) {
                send?.invoke()
                frames.first { it > seen }
            } != null
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            false
        } catch (e: Exception) {
            false
        }
        return if (answered) Probe.Alive else Probe.Silent
    }

    private fun elapsedMs(): Long = origin.elapsedNow().inWholeMilliseconds
}
