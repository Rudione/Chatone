package io.rudione.chatone.domain.download

import androidx.compose.runtime.Immutable
import io.rudione.chatone.domain.media.MediaDetails
import io.rudione.chatone.domain.media.MediaKind

enum class DownloadFormat { VIDEO, AUDIO }

enum class DownloadStatus {
    QUEUED, RUNNING, PROCESSING, DONE, FAILED;

    val isActive: Boolean get() = this == QUEUED || this == RUNNING || this == PROCESSING
}

enum class DownloadFailure { NETWORK, STORAGE, SOURCE, INTERRUPTED }

@Immutable
data class DownloadQuality(
    val id: String,
    val label: String,
    val height: Int,
    val frameRate: Int,
    val bandwidth: Long
) {
    fun estimatedBytes(seconds: Int): Long? = bandwidth.takeIf { it > 0 && seconds > 0 }?.let { it / 8 * seconds }
}

@Immutable
data class DownloadOptions(
    val qualities: List<DownloadQuality>,
    val audioAvailable: Boolean,
    val audioBandwidth: Long,
    val durationSeconds: Int,
    val supportsRange: Boolean
) {
    fun estimatedAudioBytes(seconds: Int): Long? = audioBandwidth.takeIf { it > 0 && seconds > 0 }?.let { it / 8 * seconds }
}

@Immutable
data class DownloadRange(val startSeconds: Int, val lengthSeconds: Int?) {
    companion object {
        val Whole = DownloadRange(0, null)
    }
}

@Immutable
data class DownloadRequest(
    val details: MediaDetails,
    val format: DownloadFormat,
    val qualityId: String,
    val range: DownloadRange
)

@Immutable
data class MediaDownload(
    val id: String,
    val kind: MediaKind,
    val mediaId: String,
    val title: String,
    val channelId: String,
    val channelLogin: String,
    val channelName: String,
    val channelAvatarUrl: String,
    val category: String,
    val pageUrl: String,
    val airedAtMs: Long?,
    val savedAtMs: Long,
    val durationSeconds: Int,
    val startSeconds: Int,
    val quality: String,
    val format: DownloadFormat,
    val filePath: String?,
    val thumbnailPath: String?,
    val thumbnailUrl: String,
    val sizeBytes: Long,
    val status: DownloadStatus,
    val progress: Float,
    val replayVideoId: String?,
    val replayOffsetSeconds: Int,
    val failure: DownloadFailure? = null
) {
    val playable: Boolean get() = status == DownloadStatus.DONE && filePath != null
}
