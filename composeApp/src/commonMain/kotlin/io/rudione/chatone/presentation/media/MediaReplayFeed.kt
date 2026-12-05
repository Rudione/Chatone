package io.rudione.chatone.presentation.media

import io.rudione.chatone.domain.media.MediaCatalog
import io.rudione.chatone.domain.media.MediaDetails
import io.rudione.chatone.domain.media.MediaKind
import io.rudione.chatone.domain.media.ReplayChannel
import io.rudione.chatone.domain.media.ReplayChatRenderer
import io.rudione.chatone.domain.media.ReplayLine
import io.rudione.chatone.domain.media.ReplayTimeline
import io.rudione.chatone.domain.media.revealTimesMs
import io.rudione.chatone.domain.model.DisplayMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class MediaReplayFeed(
    private val scope: CoroutineScope,
    private val catalog: MediaCatalog,
    private val renderer: ReplayChatRenderer,
    private val publish: (entries: List<ReplayEntry>, primed: Boolean) -> Unit
) {
    private var job: Job? = null
    private var channel: ReplayChannel? = null
    private var timeline = ReplayTimeline()
    private var offsetSeconds = 0
    private var publishedPrimed = false
    private val playhead = MutableStateFlow(-1)
    private val rendered = HashMap<String, DisplayMessage.PrivMsg>()
    private val renderLock = Mutex()

    fun start(details: MediaDetails) {
        val videoId = details.replayVideoId ?: return
        offsetSeconds = details.replayOffsetSeconds
        prepare(details)
        job?.cancel()
        timeline = ReplayTimeline()
        rendered.clear()
        job = scope.launch {
            playhead.collect { now -> if (now >= 0) pump(videoId) }
        }
    }

    fun moveTo(positionSeconds: Int) {
        if (job == null) return
        playhead.value = offsetSeconds + positionSeconds.coerceAtLeast(0)
    }

    private fun prepare(details: MediaDetails) {
        if (details.broadcaster.id.isBlank()) return
        val startedAt = details.createdAtMs?.takeIf { details.kind == MediaKind.VIDEO } ?: 0L
        val replayChannel = ReplayChannel(details.broadcaster.id, details.broadcaster.login.lowercase(), startedAt)
        channel = replayChannel
        scope.launch {
            renderer.prepare(replayChannel)
            rerender(timeline.lines)
        }
    }

    private suspend fun pump(videoId: String) {
        repeat(MAX_PAGES_PER_STEP) {
            val before = timeline.lines
            val from = timeline.nextFetch(playhead.value)
            if (timeline.lines !== before || timeline.primed != publishedPrimed) emit()
            if (from == null) return
            val page = fetch(videoId, from) ?: return
            val fresh = timeline.accept(from, page)
            if (fresh.isNotEmpty()) {
                render(fresh)
                scope.launch { if (renderer.loadCosmetics(fresh.map { it.userId })) rerender(fresh) }
            }
            emit()
        }
    }

    private suspend fun fetch(videoId: String, from: Int): List<ReplayLine>? = try {
        catalog.replay(videoId, from)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun rerender(lines: List<ReplayLine>) {
        render(lines)
        emit()
    }

    private suspend fun render(lines: List<ReplayLine>) {
        val replayChannel = channel ?: return
        if (lines.isEmpty()) return
        renderLock.withLock {
            val messages = renderer.render(replayChannel, lines)
            lines.forEachIndexed { i, line -> messages.getOrNull(i)?.let { rendered[line.id] = it } }
        }
    }

    private fun emit() {
        val lines = timeline.lines
        val ids = lines.mapTo(HashSet()) { it.id }
        rendered.keys.retainAll(ids)
        val reveals = lines.revealTimesMs()
        val entries = lines.indices.mapNotNull { i -> rendered[lines[i].id]?.let { ReplayEntry(reveals[i], it) } }
        publishedPrimed = timeline.primed
        publish(entries, publishedPrimed)
    }

    private companion object {
        const val MAX_PAGES_PER_STEP = 12
    }
}
