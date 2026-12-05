package io.rudione.chatone.data.download

import io.rudione.chatone.domain.download.DownloadFormat
import io.rudione.chatone.domain.download.DownloadOptions
import io.rudione.chatone.domain.download.DownloadQuality
import io.rudione.chatone.domain.media.MediaDetails
import io.rudione.chatone.domain.media.MediaKind
import io.rudione.chatone.domain.stream.StreamVariant
import kotlin.math.roundToInt

internal sealed interface ResolvedSource {
    val label: String

    class Hls(val playlistUrl: String, override val label: String) : ResolvedSource
    class File(val url: String, override val label: String) : ResolvedSource
}

internal class DownloadSourceResolver(private val variants: VodVariantSource, private val remuxer: () -> Boolean) {

    suspend fun options(details: MediaDetails): DownloadOptions? = when (details.kind) {
        MediaKind.VIDEO -> {
            val master = details.sources.firstOrNull { it.isStream }?.url
            val list = master?.let { variants.variants(it) }.orEmpty()
            val video = list.filterNot { it.isAudioOnly }
            val audio = list.firstOrNull { it.isAudioOnly }
            video.takeIf { it.isNotEmpty() }?.let {
                DownloadOptions(
                    qualities = it.map { variant -> variant.toQuality() },
                    audioAvailable = audio != null || remuxer(),
                    audioBandwidth = audio?.bandwidth ?: 0L,
                    durationSeconds = details.durationSeconds,
                    supportsRange = true
                )
            }
        }
        MediaKind.CLIP -> {
            val list = details.sources.filterNot { it.isStream }.map { source ->
                val height = source.label.removeSuffix("p").substringBefore('p').toIntOrNull() ?: 0
                DownloadQuality(source.label, source.label, height, 0, 0L)
            }
            list.takeIf { it.isNotEmpty() }?.let {
                DownloadOptions(it, audioAvailable = remuxer(), audioBandwidth = 0L, durationSeconds = details.durationSeconds, supportsRange = false)
            }
        }
    }

    suspend fun resolve(details: MediaDetails, format: DownloadFormat, qualityId: String): ResolvedSource? = when (details.kind) {
        MediaKind.VIDEO -> {
            val master = details.sources.firstOrNull { it.isStream }?.url ?: return null
            val list = variants.variants(master).orEmpty()
            val chosen = pickVariant(list, format, qualityId) ?: return null
            ResolvedSource.Hls(chosen.url, chosen.label())
        }
        MediaKind.CLIP -> {
            val files = details.sources.filterNot { it.isStream }
            val chosen = if (format == DownloadFormat.AUDIO) files.lastOrNull() else files.firstOrNull { it.label == qualityId } ?: files.firstOrNull()
            chosen?.let { ResolvedSource.File(it.url, it.label) }
        }
    }

    private fun pickVariant(list: List<StreamVariant>, format: DownloadFormat, qualityId: String): StreamVariant? {
        val video = list.filterNot { it.isAudioOnly }
        if (format == DownloadFormat.AUDIO) {
            return list.firstOrNull { it.isAudioOnly } ?: video.lastOrNull()?.takeIf { remuxer() }
        }
        return video.firstOrNull { it.groupId == qualityId } ?: video.firstOrNull()
    }

    private fun StreamVariant.toQuality() = DownloadQuality(
        id = groupId,
        label = label(),
        height = height,
        frameRate = frameRate.roundToInt(),
        bandwidth = bandwidth
    )

    private fun StreamVariant.label(): String = displayName.ifBlank { if (height > 0) "${height}p" else groupId }
}
