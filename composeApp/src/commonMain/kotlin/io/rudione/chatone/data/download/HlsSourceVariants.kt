package io.rudione.chatone.data.download

import io.rudione.chatone.domain.media.MediaDetails
import io.rudione.chatone.domain.media.MediaKind
import io.rudione.chatone.domain.media.MediaSource
import io.rudione.chatone.domain.media.MediaSourceVariants

class HlsSourceVariants(private val variants: VodVariantSource) : MediaSourceVariants {

    override suspend fun expand(details: MediaDetails): List<MediaSource>? {
        if (details.kind != MediaKind.VIDEO) return null
        val master = details.sources.singleOrNull { it.isStream } ?: return null
        val list = variants.variants(master.url)?.takeIf { it.isNotEmpty() } ?: return null
        val video = list.filterNot { it.isAudioOnly }.map { variant ->
            MediaSource(label = variant.displayName.ifBlank { "${variant.height}p" }, url = variant.url, isStream = true)
        }
        val audio = list.filter { it.isAudioOnly }.map { MediaSource(label = it.groupId, url = it.url, isStream = true, audioOnly = true) }
        return listOf(master) + video + audio
    }
}
