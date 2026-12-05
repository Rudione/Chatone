package io.rudione.chatone.data.download

import io.ktor.client.HttpClient
import io.rudione.chatone.domain.download.DownloadFailure
import io.rudione.chatone.domain.download.DownloadOptions
import io.rudione.chatone.domain.download.DownloadRequest
import io.rudione.chatone.domain.download.DownloadStatus
import io.rudione.chatone.domain.download.MediaDownload
import io.rudione.chatone.domain.download.MediaDownloads
import io.rudione.chatone.domain.media.MediaCatalog
import io.rudione.chatone.domain.media.MediaDetails
import io.rudione.chatone.domain.media.MediaKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock

class MediaDownloadRepository(
    httpClient: HttpClient,
    private val variants: VodVariantSource,
    private val catalog: MediaCatalog,
    private val platform: DownloadPlatform,
    private val scope: CoroutineScope
) : MediaDownloads {

    private val index = platform.rootDirectory?.let(::DownloadIndex)
    private val resolver = DownloadSourceResolver(variants) { platform.remuxer.isSupported }
    private val job = index?.let { DownloadJob(it, DownloadTransfer(httpClient), resolver, variants, platform.remuxer) }
    private val records = MutableStateFlow<Map<String, DownloadRecord>>(emptyMap())
    private val progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    private val pendingDetails = MutableStateFlow<Map<String, MediaDetails>>(emptyMap())
    private val running = MutableStateFlow<Pair<String, Job>?>(null)
    private val queue = Channel<String>(Channel.UNLIMITED)

    override val isSupported: Boolean = index != null

    override val items: StateFlow<List<MediaDownload>> = combine(records, progress) { stored, live ->
        val root = platform.rootDirectory ?: return@combine emptyList()
        stored.values.mapNotNull { record ->
            val value = if (record.status == DownloadStatus.DONE.name) 1f else live[record.id] ?: 0f
            record.toDomain(root, value)
        }.sortedByDescending { it.savedAtMs }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        if (index != null) {
            scope.launch {
                restore(index)
                work()
            }
            scope.launch {
                items.map { list -> list.filter { it.status.isActive } }
                    .distinctUntilChanged()
                    .conflate()
                    .collect { active ->
                        platform.keeper.update(active)
                        delay(KEEPER_INTERVAL_MS)
                    }
            }
        }
    }

    override suspend fun options(details: MediaDetails): DownloadOptions? =
        if (isSupported) runCatching { resolver.options(details) }.getOrNull() else null

    override fun start(request: DownloadRequest): String? {
        val index = index ?: return null
        val details = request.details
        val duplicate = records.value.values.firstOrNull {
            it.mediaId == details.id && it.kind == details.kind.name && it.format == request.format.name &&
                    it.qualityId == request.qualityId && it.startSeconds == request.range.startSeconds &&
                    it.requestedLengthSeconds == request.range.lengthSeconds &&
                    DownloadStatus.entries.firstOrNull { status -> status.name == it.status }?.isActive == true
        }
        if (duplicate != null) return duplicate.id
        val now = Clock.System.now().toEpochMilliseconds()
        val id = listOf(details.kind.name.lowercase(), details.id.replace(UNSAFE, "_").take(MAX_ID_PART), now.toString()).joinToString("-")
        val startSeconds = if (details.kind == MediaKind.VIDEO) request.range.startSeconds.coerceAtLeast(0) else 0
        val length = request.range.lengthSeconds?.takeIf { details.kind == MediaKind.VIDEO }
        val record = DownloadRecord(
            id = id,
            kind = details.kind.name,
            mediaId = details.id,
            title = details.title,
            channelId = details.broadcaster.id,
            channelLogin = details.broadcaster.login,
            channelName = details.broadcaster.displayName,
            channelAvatarUrl = details.broadcaster.avatarUrl,
            category = details.category,
            pageUrl = details.pageUrl,
            airedAtMs = details.createdAtMs,
            savedAtMs = now,
            durationSeconds = length ?: (details.durationSeconds - startSeconds).coerceAtLeast(0),
            startSeconds = startSeconds,
            format = request.format.name,
            thumbnailUrl = details.thumbnailUrl,
            status = DownloadStatus.QUEUED.name,
            replayVideoId = details.replayVideoId,
            replayOffsetSeconds = details.replayOffsetSeconds,
            qualityId = request.qualityId,
            requestedLengthSeconds = length
        )
        pendingDetails.update { it + (id to details) }
        records.update { it + (id to record) }
        scope.launch { index.save(record) }
        queue.trySend(id)
        return id
    }

    override fun cancel(id: String) = discard(id)

    override fun delete(id: String) = discard(id)

    override fun retry(id: String) {
        val index = index ?: return
        val record = records.value[id]?.takeIf { it.status == DownloadStatus.FAILED.name } ?: return
        val queued = record.copy(status = DownloadStatus.QUEUED.name, failure = null)
        records.update { it + (id to queued) }
        progress.update { it - id }
        scope.launch { index.save(queued) }
        queue.trySend(id)
    }

    private fun discard(id: String) {
        val index = index ?: return
        val record = records.value[id] ?: return
        records.update { it - id }
        progress.update { it - id }
        pendingDetails.update { it - id }
        val active = running.value?.takeIf { it.first == id }?.second
        scope.launch {
            active?.cancel()
            active?.join()
            index.remove(record)
        }
    }

    private fun restore(index: DownloadIndex) {
        val restored = index.load().map { record ->
            val status = DownloadStatus.entries.firstOrNull { it.name == record.status }
            when {
                status == null || status.isActive -> {
                    index.deleteFile(DownloadIndex.partName(record.id))
                    record.copy(status = DownloadStatus.FAILED.name, failure = DownloadFailure.INTERRUPTED.name).also(index::save)
                }
                status == DownloadStatus.DONE && record.fileName?.let(index::exists) != true ->
                    record.copy(status = DownloadStatus.FAILED.name, failure = DownloadFailure.STORAGE.name).also(index::save)
                else -> record
            }
        }
        records.update { current -> restored.associateBy { it.id } + current }
    }

    private suspend fun work() {
        for (id in queue) {
            val record = records.value[id]?.takeIf { it.status == DownloadStatus.QUEUED.name } ?: continue
            val task = scope.launch { execute(record) }
            running.value = id to task
            task.join()
            running.value = null
        }
    }

    private suspend fun execute(record: DownloadRecord) {
        val job = job ?: return
        val index = index ?: return
        val id = record.id
        try {
            val details = pendingDetails.value[id] ?: fetchDetails(record) ?: throw DownloadError(DownloadFailure.SOURCE)
            pendingDetails.update { it - id }
            val done = job.run(record, details) { status, value ->
                progress.update { it + (id to value) }
                if (records.value[id]?.status != status.name) mutate(id) { it.copy(status = status.name) }
            }
            if (!persist(id, done)) index.remove(done)
        } catch (e: CancellationException) {
            throw e
        } catch (e: DownloadError) {
            fail(id, e.failure)
        } catch (e: Exception) {
            fail(id, DownloadFailure.NETWORK)
        } finally {
            progress.update { it - id }
        }
    }

    private suspend fun fetchDetails(record: DownloadRecord): MediaDetails? = try {
        if (record.kind == MediaKind.CLIP.name) catalog.clip(record.mediaId) else catalog.video(record.mediaId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw DownloadError(DownloadFailure.NETWORK)
    }

    private fun fail(id: String, failure: DownloadFailure) {
        index?.deleteFile(DownloadIndex.partName(id))
        mutate(id) { it.copy(status = DownloadStatus.FAILED.name, failure = failure.name) }
    }

    private fun mutate(id: String, change: (DownloadRecord) -> DownloadRecord) {
        val current = records.value[id] ?: return
        persist(id, change(current))
    }

    private fun persist(id: String, record: DownloadRecord): Boolean {
        var kept = false
        records.update { map ->
            if (id !in map) map else {
                kept = true
                map + (id to record)
            }
        }
        if (kept) index?.save(record)
        return kept
    }

    private companion object {
        const val KEEPER_INTERVAL_MS = 900L
        const val MAX_ID_PART = 60
        val UNSAFE = Regex("[^A-Za-z0-9_]")
    }
}
