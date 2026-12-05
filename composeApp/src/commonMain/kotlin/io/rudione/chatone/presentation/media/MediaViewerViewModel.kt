package io.rudione.chatone.presentation.media

import androidx.lifecycle.viewModelScope
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.data.repository.StreamPlayerPreferencesRepository
import io.rudione.chatone.domain.download.DownloadFormat
import io.rudione.chatone.domain.download.DownloadRequest
import io.rudione.chatone.domain.download.MediaDownload
import io.rudione.chatone.domain.download.MediaDownloads
import io.rudione.chatone.domain.media.ClipOutcome
import io.rudione.chatone.domain.media.ClipStudio
import io.rudione.chatone.domain.media.MediaCatalog
import io.rudione.chatone.domain.media.MediaDetails
import io.rudione.chatone.domain.media.MediaKind
import io.rudione.chatone.domain.media.MediaModeration
import io.rudione.chatone.domain.media.MediaPerson
import io.rudione.chatone.domain.media.MediaPlayback
import io.rudione.chatone.domain.media.MediaPlaybackFactory
import io.rudione.chatone.domain.media.MediaResume
import io.rudione.chatone.domain.media.MediaSource
import io.rudione.chatone.domain.media.MediaSourceVariants
import io.rudione.chatone.domain.media.ReplayChatRenderer
import io.rudione.chatone.domain.stream.LandscapeChatMode
import io.rudione.chatone.domain.stream.StreamPlayerPreferences
import kotlinx.coroutines.launch

class MediaViewerViewModel(
    private val target: MediaViewerTarget,
    private val catalog: MediaCatalog,
    private val studio: ClipStudio,
    private val moderation: MediaModeration,
    private val variants: MediaSourceVariants,
    private val downloads: MediaDownloads,
    private val resume: MediaResume,
    private val playerPreferences: StreamPlayerPreferencesRepository,
    replayChat: ReplayChatRenderer,
    factory: MediaPlaybackFactory
) : BaseViewModel<MediaViewerState, MediaViewerEvent, MediaViewerEffect>(
    MediaViewerState(
        looping = (target as? MediaViewerTarget.Remote)?.kind == MediaKind.CLIP,
        offline = target is MediaViewerTarget.Offline,
        player = playerPreferences.load()
    )
) {

    val playback: MediaPlayback? = factory.create()
    private val replay = MediaReplayFeed(viewModelScope, catalog, replayChat) { entries, primed ->
        update { it.copy(replayMessages = entries, replayPrimed = primed) }
    }
    private val resumeKey: String? = when (target) {
        is MediaViewerTarget.Remote -> "video_${target.id}".takeIf { target.kind == MediaKind.VIDEO }
        is MediaViewerTarget.Offline -> "download_${target.downloadId}"
    }

    init {
        subscribeToEvents()
        playback?.setLooping(state.value.looping)
        load()
    }

    override suspend fun onEvent(event: MediaViewerEvent) {
        when (event) {
            MediaViewerEvent.Retry -> load()
            is MediaViewerEvent.SelectSource -> selectSource(event.index)
            MediaViewerEvent.ToggleMute -> {
                val muted = !state.value.muted
                playback?.setVolume(if (muted) 0f else state.value.volume)
                update { it.copy(muted = muted) }
            }
            is MediaViewerEvent.SetVolume -> {
                val volume = event.volume.coerceIn(0f, 1f)
                playback?.setVolume(volume)
                update { it.copy(volume = volume, muted = volume == 0f) }
            }
            is MediaViewerEvent.SetSpeed -> {
                if (!state.value.boosting) playback?.setSpeed(event.speed)
                update { it.copy(speed = event.speed) }
            }
            MediaViewerEvent.ToggleLooping -> {
                val looping = !state.value.looping
                playback?.setLooping(looping)
                update { it.copy(looping = looping) }
            }
            is MediaViewerEvent.Progress -> onProgress(event.positionSeconds)
            is MediaViewerEvent.Boost -> boost(event.active)
            is MediaViewerEvent.SetSettingsVisible -> update { it.copy(settingsVisible = event.visible) }
            MediaViewerEvent.CycleChatMode -> {
                val modes = LandscapeChatMode.entries
                setChatMode(modes[(state.value.chatMode.ordinal + 1) % modes.size])
            }
            is MediaViewerEvent.SetChatMode -> setChatMode(event.mode)
            is MediaViewerEvent.SetSideChatFraction -> savePreferences {
                it.copy(sideChatFraction = event.fraction.coerceIn(StreamPlayerPreferences.MIN_SIDE_CHAT_FRACTION, StreamPlayerPreferences.MAX_SIDE_CHAT_FRACTION))
            }
            is MediaViewerEvent.SetOverlayBounds -> savePreferences { it.copy(overlayBounds = event.bounds.sanitized()) }
            is MediaViewerEvent.SetOverlayLocked -> savePreferences { it.copy(overlayLocked = event.locked) }
            is MediaViewerEvent.SetAmbientLight -> savePreferences { it.copy(ambientLight = event.enabled) }
            is MediaViewerEvent.OpenDownload -> openDownload(event.positionSeconds)
            MediaViewerEvent.CloseDownload -> update { it.copy(download = null) }
            is MediaViewerEvent.StartDownload -> startDownload(event)
            MediaViewerEvent.DeleteClip -> deleteClip()
            MediaViewerEvent.BanCurator -> banCurator()
        }
    }

    private fun load() {
        update { it.copy(load = ViewerLoad.LOADING) }
        viewModelScope.launch {
            val details = when (target) {
                is MediaViewerTarget.Remote -> runCatching {
                    if (target.kind == MediaKind.CLIP) catalog.clip(target.id) else catalog.video(target.id)
                }.getOrNull()
                is MediaViewerTarget.Offline -> downloads.find(target.downloadId)?.toDetails()
            }
            if (details == null || details.sources.isEmpty()) {
                update { it.copy(load = if (details == null && target is MediaViewerTarget.Remote) ViewerLoad.FAILED else ViewerLoad.MISSING) }
                return@launch
            }
            val index = details.sources.indexOfFirst { it.label == PREFERRED_CLIP_QUALITY }.takeIf { it >= 0 } ?: 0
            update {
                it.copy(
                    load = ViewerLoad.READY,
                    details = details,
                    sourceIndex = index,
                    replayHasClock = details.kind == MediaKind.VIDEO && details.createdAtMs != null,
                    canDownload = downloads.isSupported && target is MediaViewerTarget.Remote
                )
            }
            val start = startSeconds()
            replay.start(details)
            playback?.load(details.sources[index], start * 1000L)
            playback?.setPlaying(true)
            replay.moveTo(start)
            expandSources(details)
            val canModerate = target is MediaViewerTarget.Remote && details.kind == MediaKind.CLIP && moderation.canModerate(details.broadcaster.id)
            update { it.copy(canModerate = canModerate) }
        }
    }

    private fun startSeconds(): Int {
        val explicit = (target as? MediaViewerTarget.Remote)?.startSeconds ?: 0
        if (explicit > 0) return explicit
        return resumeKey?.let(resume::position) ?: 0
    }

    private suspend fun expandSources(details: MediaDetails) {
        if (details.kind != MediaKind.VIDEO || target !is MediaViewerTarget.Remote) return
        val expanded = runCatching { variants.expand(details) }.getOrNull() ?: return
        update { current -> current.copy(details = current.details?.copy(sources = expanded)) }
    }

    private fun selectSource(index: Int) {
        val details = state.value.details ?: return
        val source = details.sources.getOrNull(index) ?: return
        playback?.load(source, playback.positionMs())
        update { it.copy(sourceIndex = index) }
    }

    private fun onProgress(positionSeconds: Int) {
        replay.moveTo(positionSeconds)
        if (positionSeconds > 0 && positionSeconds % RESUME_SAVE_EVERY_SECONDS == 0) rememberPosition(positionSeconds)
    }

    private fun rememberPosition(positionSeconds: Int) {
        val key = resumeKey ?: return
        resume.remember(key, positionSeconds, state.value.details?.durationSeconds ?: 0)
    }

    private fun boost(active: Boolean) {
        if (active == state.value.boosting) return
        playback?.setSpeed(if (active) maxOf(BOOST_SPEED, state.value.speed) else state.value.speed)
        update { it.copy(boosting = active) }
    }

    private fun setChatMode(mode: LandscapeChatMode) {
        savePreferences { it.copy(landscapeChatMode = mode) }
        update { it.copy(chatModeChanges = it.chatModeChanges + 1) }
    }

    private fun savePreferences(change: (StreamPlayerPreferences) -> StreamPlayerPreferences) {
        val next = change(playerPreferences.load())
        playerPreferences.save(next)
        update { it.copy(player = next) }
    }

    private fun openDownload(positionSeconds: Int) {
        val details = state.value.details ?: return
        if (!state.value.canDownload) return
        update { it.copy(download = DownloadSheetState(positionSeconds = positionSeconds.coerceAtLeast(0))) }
        viewModelScope.launch {
            val options = downloads.options(details)
            update { current -> current.copy(download = current.download?.copy(loading = false, options = options)) }
        }
    }

    private fun startDownload(event: MediaViewerEvent.StartDownload) {
        val details = state.value.details ?: return
        val id = downloads.start(DownloadRequest(details, event.format, event.qualityId, event.range))
        update { it.copy(download = null) }
        sendEffect(if (id != null) MediaViewerEffect.DownloadStarted else MediaViewerEffect.DownloadUnavailable)
    }

    private fun deleteClip() {
        val details = state.value.details ?: return
        if (state.value.busy || details.kind != MediaKind.CLIP) return
        update { it.copy(busy = true) }
        viewModelScope.launch {
            val ok = studio.delete(details.id) is ClipOutcome.Done
            update { it.copy(busy = false, deleted = ok || it.deleted) }
            sendEffect(if (ok) MediaViewerEffect.Deleted else MediaViewerEffect.ActionFailed)
        }
    }

    private fun banCurator() {
        val details = state.value.details ?: return
        val curator = details.curator ?: return
        if (state.value.busy || curator.id.isBlank()) return
        update { it.copy(busy = true) }
        viewModelScope.launch {
            val ok = moderation.ban(details.broadcaster.id, curator.id, BAN_REASON)
            update { it.copy(busy = false) }
            sendEffect(if (ok) MediaViewerEffect.Banned else MediaViewerEffect.ActionFailed)
        }
    }

    override fun onCleared() {
        playback?.let { rememberPosition((it.positionMs() / 1000).toInt()) }
        playback?.release()
        super.onCleared()
    }

    private fun MediaDownload.toDetails(): MediaDetails? {
        val path = filePath ?: return null
        return MediaDetails(
            kind = kind,
            id = mediaId,
            title = title,
            views = 0,
            createdAtMs = airedAtMs,
            durationSeconds = durationSeconds,
            thumbnailUrl = thumbnailPath?.let { FILE_SCHEME + it } ?: thumbnailUrl,
            pageUrl = pageUrl,
            broadcaster = MediaPerson(channelId, channelLogin, channelName, channelAvatarUrl),
            curator = null,
            category = category,
            replayVideoId = replayVideoId,
            replayOffsetSeconds = replayOffsetSeconds,
            sources = listOf(MediaSource(quality, FILE_SCHEME + path, isStream = false, audioOnly = format == DownloadFormat.AUDIO))
        )
    }

    private companion object {
        const val PREFERRED_CLIP_QUALITY = "720p"
        const val BAN_REASON = "Clip"
        const val BOOST_SPEED = 2f
        const val RESUME_SAVE_EVERY_SECONDS = 10
        const val FILE_SCHEME = "file://"
    }
}
