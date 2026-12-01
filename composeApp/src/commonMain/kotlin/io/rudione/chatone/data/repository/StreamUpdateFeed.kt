package io.rudione.chatone.data.repository

import io.rudione.chatone.data.remote.dto.ChannelData
import io.rudione.chatone.domain.broadcast.BroadcastCategoryRef
import io.rudione.chatone.domain.broadcast.BroadcastReading
import io.rudione.chatone.domain.broadcast.BroadcastSnapshotSource
import io.rudione.chatone.domain.broadcast.BroadcastSource
import io.rudione.chatone.domain.broadcast.BroadcastTracker
import io.rudione.chatone.domain.broadcast.StreamUpdate
import io.rudione.chatone.domain.model.IrcEvent
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

class StreamUpdateFeed(
    events: Flow<IrcEvent>,
    private val snapshots: BroadcastSnapshotSource,
    private val scope: CoroutineScope,
    private val refreshEnabled: () -> Boolean,
    private val nowMs: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val refreshDelayMs: Long = PUSH_REFRESH_DELAY_MS
) {
    private val tracker = BroadcastTracker()
    private val trackerLock = Mutex()
    private val refreshLock = SynchronizedObject()
    private val refreshes = HashMap<String, Job>()
    private val sequence = atomic(0L)
    private val _updates = MutableSharedFlow<StreamUpdate>(
        extraBufferCapacity = UPDATE_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val updates: SharedFlow<StreamUpdate> = _updates

    init {
        scope.launch {
            events.filterIsInstance<IrcEvent.BroadcastSettingsChanged>().collect { event ->
                observe(event.channelId, event.after, BroadcastSource.PUSH, event.before)
                scheduleRefresh(event.channelId)
            }
        }
    }

    suspend fun onPolled(stream: ChannelData) {
        val channelId = stream.userId.takeIf { it.isNotBlank() } ?: return
        observe(channelId, stream.toReading(), BroadcastSource.POLL)
    }

    suspend fun onEdited(channelId: String, before: BroadcastReading, after: BroadcastReading) {
        observe(channelId, after, BroadcastSource.OWN_EDIT, before)
    }

    private fun scheduleRefresh(channelId: String) {
        if (!refreshEnabled()) return
        synchronized(refreshLock) {
            refreshes.remove(channelId)?.cancel()
            refreshes[channelId] = scope.launch {
                delay(refreshDelayMs)
                snapshots.read(channelId)?.let { observe(channelId, it, BroadcastSource.POLL) }
                val self = coroutineContext.job
                synchronized(refreshLock) { if (refreshes[channelId] === self) refreshes.remove(channelId) }
            }
        }
    }

    private suspend fun observe(
        channelId: String,
        reading: BroadcastReading,
        source: BroadcastSource,
        previous: BroadcastReading? = null
    ) {
        val now = nowMs()
        val changes = trackerLock.withLock { tracker.observe(channelId, reading, source, now, previous) }
        if (changes.isEmpty()) return
        _updates.emit(StreamUpdate("stream_update_${channelId}_${now}_${sequence.incrementAndGet()}", channelId, now, changes))
    }

    private fun ChannelData.toReading(): BroadcastReading = BroadcastReading(
        title = title,
        category = BroadcastCategoryRef.of(gameId, gameName),
        tags = tags,
        language = language.takeIf { it.isNotBlank() }
    )

    private companion object {
        const val PUSH_REFRESH_DELAY_MS = 4_000L
        const val UPDATE_BUFFER = 32
    }
}
