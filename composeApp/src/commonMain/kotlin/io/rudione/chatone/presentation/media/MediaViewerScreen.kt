package io.rudione.chatone.presentation.media

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.media_action_failed
import chatone.composeapp.generated.resources.media_banned
import chatone.composeapp.generated.resources.media_close
import chatone.composeapp.generated.resources.media_deleted
import chatone.composeapp.generated.resources.media_download_started
import chatone.composeapp.generated.resources.media_download_unavailable
import chatone.composeapp.generated.resources.media_load_failed
import chatone.composeapp.generated.resources.media_missing
import chatone.composeapp.generated.resources.media_retry
import io.rudione.chatone.domain.media.MediaDetails
import io.rudione.chatone.domain.media.MediaKind
import io.rudione.chatone.presentation.components.SystemBackHandler
import io.rudione.chatone.presentation.components.expressive.expressiveGlass
import io.rudione.chatone.presentation.components.rememberScopedViewModelStoreOwner
import io.rudione.chatone.presentation.stream.StreamImmersiveEffect
import io.rudione.chatone.presentation.stream.ambient.AmbienceFromImage
import io.rudione.chatone.presentation.stream.ambient.StreamAmbience
import io.rudione.chatone.presentation.stream.rememberStreamOrientationController
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Immutable
class MediaViewerNavigation(
    val onClose: () -> Unit,
    val onOpenProfile: (String) -> Unit,
    val onOpenUrl: (String) -> Unit,
    val onClipVideo: ((MediaDetails, Float) -> Unit)? = null
)

@Composable
fun MediaViewerScreen(target: MediaViewerTarget, navigation: MediaViewerNavigation, modifier: Modifier = Modifier) {
    val session = rememberScopedViewModelStoreOwner()
    val viewModel: MediaViewerViewModel = koinViewModel(viewModelStoreOwner = session, key = target.key) { parametersOf(target) }
    val state by viewModel.state.collectAsState()
    val clock = rememberPlaybackClock(viewModel.playback, fallbackDurationMs = (state.details?.durationSeconds ?: 0) * 1000L)
    val ambience = rememberMediaAmbience(state.details?.thumbnailUrl, state.ambientLight)
    val chrome = rememberMediaChromeState()
    val playing = rememberPlaybackPlaying(viewModel.playback)
    val orientation = rememberStreamOrientationController(active = true)
    var fullscreenRequested by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<PendingAction?>(null) }
    val messages by rememberUpdatedState(rememberViewerMessages())
    val currentPlaying by rememberUpdatedState(playing)

    LaunchedEffect(viewModel) { viewModel.effect.collect { notice = messages.of(it) } }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(NOTICE_MS)
            notice = null
        }
    }
    LaunchedEffect(viewModel, clock) {
        snapshotFlow { (clock.positionMs / 1000).toInt() }.collect { viewModel.sendEvent(MediaViewerEvent.Progress(it)) }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val landscape = maxWidth > maxHeight
            StreamImmersiveEffect(enabled = landscape)
            SystemBackHandler {
                if (landscape && fullscreenRequested) {
                    fullscreenRequested = false
                    orientation.exitLandscape()
                } else navigation.onClose()
            }
            val details = state.details
            if (state.load != ViewerLoad.READY || details == null) {
                LoadingOrError(state.load, onRetry = { viewModel.sendEvent(MediaViewerEvent.Retry) }, onClose = navigation.onClose)
            } else {
                val playback = viewModel.playback
                val hasReplay = details.replayVideoId != null
                val frameActions = remember(viewModel, navigation, orientation, clock, landscape, hasReplay) {
                    MediaFrameActions(
                        onClose = navigation.onClose,
                        onTogglePlay = { playback?.setPlaying(!currentPlaying) },
                        onSeekBy = { seconds ->
                            val duration = clock.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE
                            playback?.seekTo((clock.positionMs + seconds * 1000L).coerceIn(0L, duration))
                        },
                        onToggleMute = { viewModel.sendEvent(MediaViewerEvent.ToggleMute) },
                        onVolume = { viewModel.sendEvent(MediaViewerEvent.SetVolume(it)) },
                        onOpenSettings = { viewModel.sendEvent(MediaViewerEvent.SetSettingsVisible(true)) },
                        onToggleFullscreen = {
                            fullscreenRequested = !landscape
                            if (landscape) orientation.exitLandscape() else orientation.enterLandscape()
                        },
                        onDoubleTap = if (landscape && hasReplay) ({ viewModel.sendEvent(MediaViewerEvent.CycleChatMode) }) else null,
                        onBoost = { viewModel.sendEvent(MediaViewerEvent.Boost(it)) }
                    )
                }
                val frame: @Composable (Modifier, @Composable BoxScope.() -> Unit) -> Unit = { frameModifier, overlay ->
                    MediaPlayerFrame(
                        playback = playback,
                        clock = clock,
                        chrome = chrome,
                        volume = MediaVolume(state.volume, state.muted),
                        actions = frameActions,
                        modifier = frameModifier,
                        ambience = ambience,
                        title = details.title.takeIf { landscape },
                        fullscreen = landscape,
                        boosting = state.boosting,
                        overlay = overlay
                    )
                }
                val onClip = navigation.onClipVideo?.takeIf { details.kind == MediaKind.VIDEO }?.let { clip ->
                    {
                        playback?.setPlaying(false)
                        clip(details, clock.positionMs / 1000f)
                    }
                }
                val openDownload = {
                    viewModel.sendEvent(MediaViewerEvent.SetSettingsVisible(false))
                    viewModel.sendEvent(MediaViewerEvent.OpenDownload((clock.positionMs / 1000).toInt()))
                }
                val header: @Composable (Modifier) -> Unit = { headerModifier ->
                    MediaInfoHeader(
                        state = state,
                        details = details,
                        onAsk = { pending = it },
                        onNotice = { notice = it },
                        onClip = onClip,
                        onDownload = openDownload,
                        navigation = navigation,
                        modifier = headerModifier.pointerInput(chrome) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                chrome.poke()
                            }
                        }
                    )
                }
                val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val chat: (@Composable (Modifier) -> Unit)? = if (details.replayVideoId == null) null else { chatModifier ->
                    MediaReplayChat(
                        entries = state.replayMessages,
                        nowMs = { details.replayOffsetSeconds * 1000L + clock.positionMs },
                        primed = state.replayPrimed,
                        hasClock = state.replayHasClock,
                        contentPadding = PaddingValues(bottom = if (landscape) 8.dp else bottomInset + 8.dp),
                        modifier = chatModifier
                    )
                }
                if (landscape) {
                    MediaLandscapeLayout(state, ambience, viewModel::sendEvent, frame, chat)
                } else {
                    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                        MediaPortraitLayout(
                            topInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding(),
                            ambience = ambience,
                            headerVisible = chat == null || chrome.visible || !playing,
                            frame = frame,
                            header = header,
                            chat = chat
                        )
                    }
                }
                MediaSettingsPanel(
                    state = state,
                    landscape = landscape,
                    onEvent = viewModel::sendEvent,
                    onDownload = openDownload,
                    header = if (landscape) ({ header(Modifier) }) else null
                )
                MediaDownloadSheet(state.download, landscape, viewModel::sendEvent)
            }
            NoticeToast(notice, Modifier.align(Alignment.BottomCenter))
        }
    }
    MediaConfirmDialog(
        action = pending,
        curatorName = state.details?.curator?.displayName.orEmpty(),
        onDismiss = { pending = null },
        onConfirm = { action ->
            pending = null
            viewModel.sendEvent(if (action == PendingAction.DELETE) MediaViewerEvent.DeleteClip else MediaViewerEvent.BanCurator)
        }
    )
}

@Composable
private fun LoadingOrError(load: ViewerLoad, onRetry: () -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.Center) {
        if (load == ViewerLoad.LOADING) {
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp)
            return@Box
        }
        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(if (load == ViewerLoad.MISSING) Res.string.media_missing else Res.string.media_load_failed),
                style = MaterialTheme.typography.bodyLarge
            )
            Row {
                TextButton(onClick = onRetry) { Text(stringResource(Res.string.media_retry)) }
                TextButton(onClick = onClose) { Text(stringResource(Res.string.media_close)) }
            }
        }
    }
}

@Composable
private fun NoticeToast(notice: String?, modifier: Modifier) {
    AnimatedVisibility(
        visible = notice != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 18.dp)
    ) {
        Text(
            notice.orEmpty(),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.expressiveGlass(CircleShape).padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}

@Immutable
private class ViewerMessages(
    val deleted: String,
    val banned: String,
    val failed: String,
    val downloadStarted: String,
    val downloadUnavailable: String
) {
    fun of(effect: MediaViewerEffect): String = when (effect) {
        MediaViewerEffect.Deleted -> deleted
        MediaViewerEffect.Banned -> banned
        MediaViewerEffect.ActionFailed -> failed
        MediaViewerEffect.DownloadStarted -> downloadStarted
        MediaViewerEffect.DownloadUnavailable -> downloadUnavailable
    }
}

@Composable
private fun rememberViewerMessages(): ViewerMessages {
    val deleted = stringResource(Res.string.media_deleted)
    val banned = stringResource(Res.string.media_banned)
    val failed = stringResource(Res.string.media_action_failed)
    val started = stringResource(Res.string.media_download_started)
    val unavailable = stringResource(Res.string.media_download_unavailable)
    return remember(deleted, banned, failed, started, unavailable) { ViewerMessages(deleted, banned, failed, started, unavailable) }
}

@Composable
private fun rememberMediaAmbience(thumbnailUrl: String?, enabled: Boolean): StreamAmbience? {
    if (!enabled) return null
    val ambience = remember { StreamAmbience() }
    LaunchedEffect(ambience) { ambience.animate() }
    if (!thumbnailUrl.isNullOrBlank()) AmbienceFromImage(thumbnailUrl, ambience)
    return ambience
}

private const val NOTICE_MS = 2_600L
