package io.rudione.chatone.data.platform

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.utils.io.readBuffer
import io.rudione.chatone.data.remote.stream.TwitchHlsPlaylist
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.stream.StreamErrorKind
import io.rudione.chatone.domain.stream.StreamManifest
import io.rudione.chatone.domain.stream.StreamManifestResult
import io.rudione.chatone.domain.stream.StreamManifestSource
import io.rudione.chatone.util.link.OutboundUrlPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.io.readByteArray

internal class PlatformStreamManifestSource(
    private val twitch: StreamManifestSource,
    private val registry: PlatformRegistry,
    private val httpClient: () -> HttpClient
) : StreamManifestSource {

    override suspend fun fetchManifest(channelLogin: String, supportedCodecs: String): StreamManifestResult {
        if (ChannelRef.isTwitchKey(channelLogin)) return twitch.fetchManifest(channelLogin, supportedCodecs)
        val channel = ChannelRef.fromKey(channelLogin) ?: return StreamManifestResult.Failed(StreamErrorKind.NOT_FOUND)
        val locator = registry[channel.platform]?.playback ?: return StreamManifestResult.Failed(StreamErrorKind.UNKNOWN)
        val source = when (val outcome = locator.locate(channel)) {
            is PlatformOutcome.Success -> outcome.value ?: return StreamManifestResult.Offline
            is PlatformOutcome.Failure -> return StreamManifestResult.Failed(outcome.failure.toErrorKind())
        }
        val body = fetchPlaylist(source.masterPlaylistUrl) ?: return StreamManifestResult.Failed(StreamErrorKind.NETWORK)
        val parsed = TwitchHlsPlaylist.parseMaster(body) ?: return StreamManifestResult.Failed(StreamErrorKind.UNKNOWN)
        val playable = parsed.variants.filter { it.url.startsWith("https://") && OutboundUrlPolicy.isFetchAllowed(it.url) }
        if (playable.isEmpty() || playable.size != parsed.variants.size) return StreamManifestResult.Failed(StreamErrorKind.UNKNOWN)
        return StreamManifestResult.Ready(
            StreamManifest(
                channelLogin = channel.key,
                playlist = parsed.sanitizedPlaylist,
                variants = playable,
                serving = parsed.serving,
                playSessionId = "",
                clockOffsetMs = 0L
            )
        )
    }

    private suspend fun fetchPlaylist(url: String): String? {
        if (!url.startsWith("https://") || !OutboundUrlPolicy.isFetchAllowed(url)) return null
        return try {
            withTimeout(REQUEST_TIMEOUT_MS) {
                httpClient().prepareGet(url).execute { response ->
                    if (response.status != HttpStatusCode.OK) return@execute null
                    val declared = response.contentLength()
                    if (declared != null && declared > TwitchHlsPlaylist.MAX_PLAYLIST_CHARS) return@execute null
                    val bytes = response.bodyAsChannel().readBuffer(TwitchHlsPlaylist.MAX_PLAYLIST_CHARS.toLong() + 1).readByteArray()
                    if (bytes.size > TwitchHlsPlaylist.MAX_PLAYLIST_CHARS) null else bytes.decodeToString()
                }
            }
        } catch (e: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.w("Platform playlist request failed: ${e::class.simpleName}", tag = TAG)
            null
        }
    }

    private fun PlatformFailure.toErrorKind(): StreamErrorKind = when (this) {
        PlatformFailure.NotFound, PlatformFailure.InvalidInput -> StreamErrorKind.NOT_FOUND
        PlatformFailure.Forbidden, PlatformFailure.Unauthorized -> StreamErrorKind.FORBIDDEN
        PlatformFailure.Network, is PlatformFailure.RateLimited -> StreamErrorKind.NETWORK
        else -> StreamErrorKind.UNKNOWN
    }

    private companion object {
        const val TAG = "PlatformStream"
        const val REQUEST_TIMEOUT_MS = 15_000L
    }
}
