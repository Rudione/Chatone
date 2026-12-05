package io.rudione.chatone.domain.download

import io.rudione.chatone.domain.media.MediaDetails
import kotlinx.coroutines.flow.StateFlow

interface MediaDownloads {
    val isSupported: Boolean
    val items: StateFlow<List<MediaDownload>>

    suspend fun options(details: MediaDetails): DownloadOptions?

    fun start(request: DownloadRequest): String?

    fun cancel(id: String)

    fun retry(id: String)

    fun delete(id: String)

    fun find(id: String): MediaDownload? = items.value.firstOrNull { it.id == id }
}

interface DownloadKeeper {
    fun update(active: List<MediaDownload>)
}

interface MediaRemuxer {
    val isSupported: Boolean

    suspend fun remux(input: String, output: String, audioOnly: Boolean): Boolean
}
