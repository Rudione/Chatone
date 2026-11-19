package io.rudione.chatone.data.repository

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.remote.MinuteWatched
import io.rudione.chatone.data.remote.TwitchWatchClient
import io.rudione.chatone.data.remote.WatchBroadcast
import io.rudione.chatone.data.remote.stream.WatchBeacon
import io.rudione.chatone.data.remote.stream.WatchBeaconClient
import io.rudione.chatone.data.remote.stream.WatchBeaconSetup
import io.rudione.chatone.domain.points.WatchActivitySink
import io.rudione.chatone.domain.points.WatchMinutePlan
import io.rudione.chatone.domain.points.WatchStreakSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Clock

class MinuteWatchedReporter(
    private val client: TwitchWatchClient,
    private val beacons: WatchBeaconClient,
    private val sessions: ViewerSessionProvider,
    private val streaks: WatchStreakSource,
    private val scope: CoroutineScope,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : WatchActivitySink {

    private var watching: String? = null
    private var job: Job? = null

    override fun onPlayback(channelLogin: String?, playing: Boolean) {
        val target = channelLogin?.trim()?.removePrefix("#")?.lowercase()
            ?.takeIf { playing && it.isNotEmpty() }
        if (target == watching) return
        job?.cancel()
        watching = target
        job = target?.let { login -> scope.launch { watch(login) } }
    }

    private suspend fun CoroutineScope.watch(login: String) {
        streaks.refresh(login)
        val credit = BeaconState()
        var broadcast: WatchBroadcast? = null
        var minutes = 0
        delay(WatchMinutePlan.BEACON_WARMUP_MS)
        while (isActive) {
            sessions.current()?.let { session -> credit.tick(login, session.gqlToken) }
            delay(WatchMinutePlan.MINUTE_MS)
            val session = sessions.current() ?: continue
            val live = broadcast ?: client.broadcast(login)?.also { broadcast = it } ?: continue
            if (client.reportMinute(MinuteWatched(session.userId, login, live))) {
                minutes++
                if (WatchMinutePlan.shouldRefreshStreak(minutes)) streaks.refresh(login)
            } else {
                broadcast = null
            }
        }
    }

    private inner class BeaconState {
        private var beacon: WatchBeacon? = null
        private var preparedAtMs = 0L
        private var token = ""
        private var anonymousUntilMs = 0L

        suspend fun tick(login: String, sessionToken: String) {
            val time = now()
            if (sessionToken != token) {
                token = sessionToken
                beacon = null
                anonymousUntilMs = 0L
            }
            if (time < anonymousUntilMs) return
            val current = beacon?.takeIf { time - preparedAtMs < WatchMinutePlan.BEACON_REFRESH_MS } ?: prepare(login, time) ?: return
            if (!beacons.ping(current)) beacon = null
        }

        private suspend fun prepare(login: String, time: Long): WatchBeacon? =
            when (val setup = beacons.prepare(login, token)) {
                is WatchBeaconSetup.Ready -> setup.beacon.also {
                    beacon = it
                    preparedAtMs = time
                }
                WatchBeaconSetup.Anonymous -> {
                    Napier.w("Watch beacon: token is not bound to the viewer, drops progress will not count", tag = TAG)
                    anonymousUntilMs = time + WatchMinutePlan.BEACON_REFRESH_MS
                    null
                }
                WatchBeaconSetup.Unavailable -> null
            }
    }

    private companion object {
        const val TAG = "TwitchWatch"
    }
}
