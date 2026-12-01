package io.rudione.chatone.data.repository

import io.github.aakira.napier.Napier
import io.rudione.chatone.domain.streamer.OwnStreamStatus
import io.rudione.chatone.domain.streamer.StreamerAutomationRules
import io.rudione.chatone.domain.streamer.StreamerModeTrigger
import io.rudione.chatone.domain.streamer.StreamerSignals
import io.rudione.chatone.domain.streamer.StreamingAppProbe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Clock

class StreamerModeAutomation(
    private val controller: StreamerModeController,
    private val probe: StreamingAppProbe,
    private val ownStream: OwnStreamStatus,
    private val scope: CoroutineScope,
    private val nowMs: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val probeIntervalMs: Long = PROBE_INTERVAL_MS,
    private val liveIntervalMs: Long = LIVE_INTERVAL_MS
) {
    private val _signals = MutableStateFlow<StreamerSignals?>(null)
    val signals: StateFlow<StreamerSignals?> = _signals.asStateFlow()

    val isSupported: Boolean get() = probe.isSupported

    private var job: Job? = null

    fun start() {
        if (job?.isActive == true || !probe.isSupported) return
        job = scope.launch {
            controller.state
                .map { it.options.trigger }
                .distinctUntilChanged()
                .collectLatest { trigger ->
                    _signals.value = null
                    if (trigger != StreamerModeTrigger.MANUAL) follow(trigger)
                }
        }
    }

    private suspend fun follow(trigger: StreamerModeTrigger) {
        var applied: Boolean? = null
        var live: Boolean? = null
        var liveCheckedAt: Long? = null
        while (true) {
            val running = runCatching { probe.isRunning() }
                .onFailure { if (it is CancellationException) throw it }
                .getOrElse {
                    Napier.w("Streaming app probe failed: ${it::class.simpleName}", tag = TAG)
                    false
                }
            if (StreamerAutomationRules.needsLiveCheck(trigger, running)) {
                val checkedAt = liveCheckedAt
                if (checkedAt == null || nowMs() - checkedAt >= liveIntervalMs) {
                    live = ownStream.isLive() ?: live
                    liveCheckedAt = nowMs()
                }
            } else {
                live = null
                liveCheckedAt = null
            }
            val signals = StreamerSignals(trigger, running, live)
            _signals.value = signals
            val wanted = StreamerAutomationRules.wanted(signals)
            if (wanted != null && wanted != applied) {
                controller.applyAutomatic(wanted)
                applied = wanted
            }
            delay(probeIntervalMs)
        }
    }

    private companion object {
        const val TAG = "StreamerAutomation"
        const val PROBE_INTERVAL_MS = 4_000L
        const val LIVE_INTERVAL_MS = 45_000L
    }
}
