package io.rudione.chatone.data.download

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.readBuffer
import io.rudione.chatone.data.remote.stream.TwitchHlsPlaylist
import io.rudione.chatone.domain.stream.StreamVariant
import kotlinx.coroutines.CancellationException
import kotlinx.io.readString

class VodVariantSource(private val httpClient: HttpClient) {

    suspend fun variants(masterUrl: String): List<StreamVariant>? {
        val text =
            fetchText(masterUrl, TwitchHlsPlaylist.MAX_PLAYLIST_CHARS.toLong()) ?: return null
        val parsed = TwitchHlsPlaylist.parseMaster(text) ?: return null
        return parsed.variants
            .filter { it.url.startsWith("https://") }
            .sortedWith(compareByDescending<StreamVariant> { it.height }.thenByDescending { it.frameRate }
                .thenByDescending { it.bandwidth })
    }

    suspend fun fetchText(url: String, maxBytes: Long): String? = try {
        val response = httpClient.get(url)
        if (!response.status.isSuccess()) null
        else response.bodyAsChannel().readBuffer(maxBytes + 1).readString()
            .takeIf { it.length <= maxBytes }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
