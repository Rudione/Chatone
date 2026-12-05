package io.rudione.chatone.data.download

import io.rudione.chatone.domain.download.DownloadKeeper
import io.rudione.chatone.domain.download.MediaDownload
import io.rudione.chatone.domain.download.MediaRemuxer

class DownloadPlatform(
    val rootDirectory: String?,
    val keeper: DownloadKeeper = IdleDownloadKeeper,
    val remuxer: MediaRemuxer = PassthroughRemuxer
) {
    val isSupported: Boolean get() = rootDirectory != null

    companion object {
        val Unsupported = DownloadPlatform(rootDirectory = null)
    }
}

object IdleDownloadKeeper : DownloadKeeper {
    override fun update(active: List<MediaDownload>) = Unit
}

object PassthroughRemuxer : MediaRemuxer {
    override val isSupported: Boolean = false

    override suspend fun remux(input: String, output: String, audioOnly: Boolean): Boolean = false
}
