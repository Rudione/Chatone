package io.rudione.chatone.domain.download

import io.rudione.chatone.domain.media.MediaKind
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

enum class DownloadKindFilter { ALL, STREAMS, CLIPS }

object DownloadLibrary {

    fun dayOf(download: MediaDownload, zone: TimeZone): LocalDate =
        Instant.fromEpochMilliseconds(download.airedAtMs ?: download.savedAtMs).toLocalDateTime(zone).date

    fun matches(download: MediaDownload, kind: DownloadKindFilter): Boolean = when (kind) {
        DownloadKindFilter.ALL -> true
        DownloadKindFilter.STREAMS -> download.kind == MediaKind.VIDEO
        DownloadKindFilter.CLIPS -> download.kind == MediaKind.CLIP
    }

    fun counts(items: List<MediaDownload>): Map<DownloadKindFilter, Int> =
        DownloadKindFilter.entries.associateWith { filter -> items.count { matches(it, filter) } }

    fun days(items: List<MediaDownload>, kind: DownloadKindFilter, zone: TimeZone): List<LocalDate> =
        items.asSequence()
            .filter { matches(it, kind) }
            .map { dayOf(it, zone) }
            .distinct()
            .sortedDescending()
            .toList()

    fun visible(
        items: List<MediaDownload>,
        kind: DownloadKindFilter,
        day: LocalDate?,
        zone: TimeZone
    ): List<MediaDownload> =
        items.asSequence()
            .filter { matches(it, kind) }
            .filter { day == null || dayOf(it, zone) == day }
            .sortedWith(compareByDescending<MediaDownload> { it.status.isActive }.thenByDescending { it.savedAtMs })
            .toList()

    fun totalBytes(items: List<MediaDownload>): Long =
        items.filter { it.status == DownloadStatus.DONE }.sumOf { it.sizeBytes.coerceAtLeast(0L) }
}
