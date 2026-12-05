package io.rudione.chatone.data.download

import io.rudione.chatone.domain.download.DownloadFailure
import io.rudione.chatone.domain.download.DownloadFormat
import io.rudione.chatone.domain.download.DownloadRange
import io.rudione.chatone.domain.download.DownloadStatus
import io.rudione.chatone.domain.download.MediaRemuxer
import io.rudione.chatone.domain.media.MediaDetails
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.io.Sink
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.math.roundToInt

internal fun interface DownloadReporter {
    fun report(status: DownloadStatus, progress: Float)
}

internal class DownloadJob(
    private val index: DownloadIndex,
    private val transfer: DownloadTransfer,
    private val resolver: DownloadSourceResolver,
    private val variants: VodVariantSource,
    private val remuxer: MediaRemuxer
) {

    suspend fun run(record: DownloadRecord, details: MediaDetails, reporter: DownloadReporter): DownloadRecord {
        if (!index.ensureRoot()) throw DownloadError(DownloadFailure.STORAGE)
        val format = DownloadFormat.entries.firstOrNull { it.name == record.format } ?: DownloadFormat.VIDEO
        val source = resolver.resolve(details, format, record.qualityId) ?: throw DownloadError(DownloadFailure.SOURCE)
        val part = DownloadIndex.partName(record.id)
        index.deleteFile(part)
        val thumbnail = saveThumbnail(record)
        reporter.report(DownloadStatus.RUNNING, 0f)
        val fetched = when (source) {
            is ResolvedSource.Hls -> fetchHls(source, record, part, reporter)
            is ResolvedSource.File -> fetchFile(source, part, reporter)
        }
        reporter.report(DownloadStatus.PROCESSING, 1f)
        val fileName = finalize(record.id, part, format, fetched.container)
        return record.copy(
            status = DownloadStatus.DONE.name,
            fileName = fileName,
            thumbnailName = thumbnail,
            quality = if (format == DownloadFormat.AUDIO) "" else source.label,
            sizeBytes = index.size(fileName),
            durationSeconds = fetched.durationSeconds ?: record.durationSeconds,
            startSeconds = fetched.startSeconds,
            replayOffsetSeconds = record.replayOffsetSeconds + fetched.startSeconds,
            failure = null
        )
    }

    private suspend fun fetchHls(source: ResolvedSource.Hls, record: DownloadRecord, part: String, reporter: DownloadReporter): Fetched {
        val text = variants.fetchText(source.playlistUrl, MAX_PLAYLIST_BYTES) ?: throw DownloadError(DownloadFailure.NETWORK)
        val playlist = HlsVodPlaylist.parse(text, source.playlistUrl) ?: throw DownloadError(DownloadFailure.SOURCE)
        val range = DownloadRange(record.startSeconds, record.requestedLengthSeconds)
        val segments = HlsVodPlaylist.select(playlist, range)
        if (segments.isEmpty()) throw DownloadError(DownloadFailure.SOURCE)
        openSink(part).use { sink ->
            playlist.initUrl?.let { transfer.write(sink, transfer.bytes(it, MAX_SEGMENT_BYTES)) }
            var done = 0
            coroutineScope {
                segments.chunked(PARALLEL_SEGMENTS).forEach { window ->
                    coroutineContext.ensureActive()
                    val parts = window.map { segment -> async { transfer.bytes(segment.url, MAX_SEGMENT_BYTES) } }.awaitAll()
                    parts.forEach { transfer.write(sink, it) }
                    done += window.size
                    reporter.report(DownloadStatus.RUNNING, done.toFloat() / segments.size)
                }
            }
            flush(sink)
        }
        val first = segments.first()
        val seconds = segments.sumOf { it.durationSeconds }.roundToInt()
        return Fetched(
            container = if (playlist.fragmented) Container.FRAGMENTED_MP4 else Container.TRANSPORT_STREAM,
            durationSeconds = seconds,
            startSeconds = first.startSeconds.roundToInt()
        )
    }

    private suspend fun fetchFile(source: ResolvedSource.File, part: String, reporter: DownloadReporter): Fetched {
        openSink(part).use { sink ->
            var lastReported = 0f
            transfer.stream(source.url, sink) { written, total ->
                if (total != null && total > 0) {
                    val progress = (written.toFloat() / total).coerceIn(0f, 1f)
                    if (progress - lastReported >= PROGRESS_STEP) {
                        lastReported = progress
                        reporter.report(DownloadStatus.RUNNING, progress)
                    }
                }
            }
            flush(sink)
        }
        return Fetched(container = Container.MP4, durationSeconds = null, startSeconds = 0)
    }

    private suspend fun finalize(id: String, part: String, format: DownloadFormat, container: Container): String {
        val audio = format == DownloadFormat.AUDIO
        val target = id + if (audio) AUDIO_EXTENSION else VIDEO_EXTENSION
        index.deleteFile(target)
        val needsRemux = audio || container == Container.TRANSPORT_STREAM
        if (needsRemux && remuxer.isSupported) {
            val muxed = id + MUX_SUFFIX
            index.deleteFile(muxed)
            val ok = remuxer.remux(index.path(part), index.path(muxed), audioOnly = audio)
            if (ok && index.size(muxed) > 0 && index.move(muxed, target)) {
                index.deleteFile(part)
                return target
            }
            index.deleteFile(muxed)
        }
        val fallback = when {
            !needsRemux -> target
            container == Container.TRANSPORT_STREAM -> id + TS_EXTENSION
            audio && container == Container.MP4 -> id + VIDEO_EXTENSION
            else -> target
        }
        if (!index.move(part, fallback)) throw DownloadError(DownloadFailure.STORAGE)
        return fallback
    }

    private suspend fun saveThumbnail(record: DownloadRecord): String? {
        val url = record.thumbnailUrl.takeIf { it.startsWith("https://") } ?: return null
        val name = record.id + THUMB_EXTENSION
        return runCatching {
            val bytes = transfer.bytes(url, MAX_THUMB_BYTES)
            openSink(name).use { sink -> transfer.write(sink, bytes); flush(sink) }
            name
        }.getOrNull()
    }

    private fun openSink(name: String): Sink = try {
        SystemFileSystem.sink(Path(index.path(name))).buffered()
    } catch (e: Exception) {
        throw DownloadError(DownloadFailure.STORAGE)
    }

    private fun flush(sink: Sink) {
        try {
            sink.flush()
        } catch (e: Exception) {
            throw DownloadError(DownloadFailure.STORAGE)
        }
    }

    private enum class Container { MP4, FRAGMENTED_MP4, TRANSPORT_STREAM }

    private class Fetched(val container: Container, val durationSeconds: Int?, val startSeconds: Int)

    private companion object {
        const val PARALLEL_SEGMENTS = 3
        const val MAX_PLAYLIST_BYTES = 8_000_000L
        const val MAX_SEGMENT_BYTES = 64L * 1024 * 1024
        const val MAX_THUMB_BYTES = 4L * 1024 * 1024
        const val PROGRESS_STEP = 0.01f
        const val VIDEO_EXTENSION = ".mp4"
        const val AUDIO_EXTENSION = ".m4a"
        const val TS_EXTENSION = ".ts"
        const val THUMB_EXTENSION = ".jpg"
        const val MUX_SUFFIX = ".mux"
    }
}
