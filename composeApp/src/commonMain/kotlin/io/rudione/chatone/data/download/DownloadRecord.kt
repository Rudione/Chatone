package io.rudione.chatone.data.download

import io.rudione.chatone.domain.download.DownloadFailure
import io.rudione.chatone.domain.download.DownloadFormat
import io.rudione.chatone.domain.download.DownloadStatus
import io.rudione.chatone.domain.download.MediaDownload
import io.rudione.chatone.domain.media.MediaKind
import kotlinx.serialization.Serializable

@Serializable
internal data class DownloadRecord(
    val id: String,
    val kind: String,
    val mediaId: String,
    val title: String = "",
    val channelId: String = "",
    val channelLogin: String = "",
    val channelName: String = "",
    val channelAvatarUrl: String = "",
    val category: String = "",
    val pageUrl: String = "",
    val airedAtMs: Long? = null,
    val savedAtMs: Long = 0L,
    val durationSeconds: Int = 0,
    val startSeconds: Int = 0,
    val quality: String = "",
    val format: String = DownloadFormat.VIDEO.name,
    val fileName: String? = null,
    val thumbnailName: String? = null,
    val thumbnailUrl: String = "",
    val sizeBytes: Long = 0L,
    val status: String = DownloadStatus.QUEUED.name,
    val replayVideoId: String? = null,
    val replayOffsetSeconds: Int = 0,
    val failure: String? = null,
    val sourceUrl: String = "",
    val qualityId: String = "",
    val requestedLengthSeconds: Int? = null
)

internal fun DownloadRecord.toDomain(root: String, progress: Float = 0f): MediaDownload? {
    val mediaKind = MediaKind.entries.firstOrNull { it.name == kind } ?: return null
    return MediaDownload(
        id = id,
        kind = mediaKind,
        mediaId = mediaId,
        title = title,
        channelId = channelId,
        channelLogin = channelLogin,
        channelName = channelName,
        channelAvatarUrl = channelAvatarUrl,
        category = category,
        pageUrl = pageUrl,
        airedAtMs = airedAtMs,
        savedAtMs = savedAtMs,
        durationSeconds = durationSeconds,
        startSeconds = startSeconds,
        quality = quality,
        format = DownloadFormat.entries.firstOrNull { it.name == format } ?: DownloadFormat.VIDEO,
        filePath = fileName?.let { DownloadPaths.join(root, it) },
        thumbnailPath = thumbnailName?.let { DownloadPaths.join(root, it) },
        thumbnailUrl = thumbnailUrl,
        sizeBytes = sizeBytes,
        status = DownloadStatus.entries.firstOrNull { it.name == status } ?: DownloadStatus.FAILED,
        progress = progress,
        replayVideoId = replayVideoId,
        replayOffsetSeconds = replayOffsetSeconds,
        failure = failure?.let { name -> DownloadFailure.entries.firstOrNull { it.name == name } }
    )
}

internal object DownloadPaths {
    private val SafeName = Regex("^[A-Za-z0-9._-]{1,120}$")

    fun isSafe(name: String): Boolean = SafeName.matches(name) && name != "." && name != ".."

    fun join(root: String, name: String): String {
        require(isSafe(name)) { "Bad download file name" }
        return root.trimEnd('/', '\\') + "/" + name
    }
}
