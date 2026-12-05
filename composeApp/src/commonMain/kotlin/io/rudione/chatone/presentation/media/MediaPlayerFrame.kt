package io.rudione.chatone.presentation.media

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.rudione.chatone.domain.media.MediaPlayback
import io.rudione.chatone.domain.media.PlaybackPhase
import io.rudione.chatone.presentation.stream.ambient.StreamAmbience
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Stable
class PlaybackClock internal constructor() {
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set

    val fraction: Float get() = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

    internal fun update(positionMs: Long, durationMs: Long) {
        this.positionMs = positionMs
        this.durationMs = durationMs
    }
}

@Composable
internal fun rememberPlaybackClock(playback: MediaPlayback?, fallbackDurationMs: Long = 0L): PlaybackClock {
    val clock = remember(playback) { PlaybackClock() }
    val fallback by rememberUpdatedState(fallbackDurationMs)
    LaunchedEffect(playback, clock) {
        while (playback != null) {
            clock.update(playback.positionMs(), playback.durationMs().takeIf { it > 0L } ?: fallback)
            delay(CLOCK_TICK_MS)
        }
    }
    return clock
}

@Stable
class MediaChromeState {
    var visible by mutableStateOf(true)
        private set
    var touches by mutableIntStateOf(0)
        private set

    fun toggle() {
        visible = !visible
        touches++
    }

    fun poke() {
        visible = true
        touches++
    }

    fun hide() {
        visible = false
    }
}

@Composable
internal fun rememberMediaChromeState(): MediaChromeState = remember { MediaChromeState() }

@Composable
internal fun rememberPlaybackPlaying(playback: MediaPlayback?): Boolean {
    val playing by (playback?.playing ?: NotPlaying).collectAsState()
    return playing
}

@Immutable
class MediaVolume(val level: Float, val muted: Boolean)

@Composable
internal fun MediaPlayerFrame(
    playback: MediaPlayback?,
    clock: PlaybackClock,
    chrome: MediaChromeState,
    volume: MediaVolume,
    actions: MediaFrameActions,
    modifier: Modifier = Modifier,
    ambience: StreamAmbience? = null,
    title: String? = null,
    fullscreen: Boolean = false,
    boosting: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit = {}
) {
    val phase by (playback?.phase ?: IdlePhase).collectAsState()
    val playing = rememberPlaybackPlaying(playback)
    var scrubbing by remember { mutableStateOf<Float?>(null) }
    val controlsShown = (chrome.visible || !playing) && !boosting
    LaunchedEffect(chrome.visible, playing, chrome.touches, scrubbing) {
        if (chrome.visible && playing && scrubbing == null) {
            delay(CONTROLS_HIDE_MS)
            chrome.hide()
        }
    }
    Box(
        modifier.background(Color.Black)
            .mediaPlayerGestures(onTap = chrome::toggle, onDoubleTap = actions.onDoubleTap, onBoost = actions.onBoost)
    ) {
        MediaVideoSurface(playback, Modifier.fillMaxSize(), frameSink = ambience?.takeIf { playing })
        if (phase == PlaybackPhase.LOADING) {
            CircularProgressIndicator(
                Modifier.size(34.dp).align(Alignment.Center),
                color = Color.White,
                strokeWidth = 3.dp
            )
        }
        AnimatedVisibility(
            visible = !controlsShown,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        ) {
            PlaybackProgressLine(clock, Modifier.fillMaxWidth().height(PROGRESS_LINE_HEIGHT))
        }
        overlay()
        AnimatedVisibility(
            visible = controlsShown,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            MediaControls(
                clock = clock,
                playing = playing,
                loading = phase == PlaybackPhase.LOADING,
                volume = volume,
                title = title,
                fullscreen = fullscreen,
                scrubbing = scrubbing,
                actions = actions,
                onScrub = {
                    scrubbing = it
                    chrome.poke()
                },
                onScrubFinished = {
                    scrubbing?.let { fraction -> playback?.seekTo((fraction * clock.durationMs).toLong()) }
                    scrubbing = null
                },
                onInteract = chrome::poke
            )
        }
        AnimatedVisibility(
            visible = boosting,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp)
        ) {
            BoostBadge()
        }
    }
}

private val IdlePhase: StateFlow<PlaybackPhase> = MutableStateFlow(PlaybackPhase.ERROR)
private val NotPlaying: StateFlow<Boolean> = MutableStateFlow(false)
private const val CLOCK_TICK_MS = 250L
private const val CONTROLS_HIDE_MS = 3_000L
private val PROGRESS_LINE_HEIGHT = 2.5.dp
