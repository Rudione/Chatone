package io.rudione.chatone.domain.streamer

enum class StreamerModeTrigger { MANUAL, OBS_RUNNING, OBS_LIVE }

data class StreamerSignals(
    val trigger: StreamerModeTrigger,
    val obsRunning: Boolean,
    val live: Boolean?
)

interface StreamingAppProbe {
    val isSupported: Boolean
    suspend fun isRunning(): Boolean
}

fun interface OwnStreamStatus {
    suspend fun isLive(): Boolean?
}

object StreamerAutomationRules {
    fun wanted(signals: StreamerSignals): Boolean? = when (signals.trigger) {
        StreamerModeTrigger.MANUAL -> null
        StreamerModeTrigger.OBS_RUNNING -> signals.obsRunning
        StreamerModeTrigger.OBS_LIVE -> if (!signals.obsRunning) false else signals.live
    }

    fun needsLiveCheck(trigger: StreamerModeTrigger, obsRunning: Boolean): Boolean =
        trigger == StreamerModeTrigger.OBS_LIVE && obsRunning

    fun fromKey(key: String?): StreamerModeTrigger =
        StreamerModeTrigger.entries.firstOrNull { it.name == key } ?: StreamerModeTrigger.MANUAL
}
