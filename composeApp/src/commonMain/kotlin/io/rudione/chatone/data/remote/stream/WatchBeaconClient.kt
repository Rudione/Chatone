package io.rudione.chatone.data.remote.stream

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.client.request.prepareRequest
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readRemaining
import io.rudione.chatone.data.remote.GqlReply
import io.rudione.chatone.data.remote.ViewerGqlTransport
import io.rudione.chatone.data.remote.obj
import io.rudione.chatone.data.remote.str
import io.rudione.chatone.util.link.OutboundUrlPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.io.readByteArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.random.Random

class WatchBeacon internal constructor(val channelLogin: String, internal val mediaPlaylistUrl: String)

sealed interface WatchBeaconSetup {
    data class Ready(val beacon: WatchBeacon) : WatchBeaconSetup
    data object Anonymous : WatchBeaconSetup
    data object Unavailable : WatchBeaconSetup
}

class WatchBeaconClient(
    private val httpClient: HttpClient,
    private val transport: ViewerGqlTransport,
    private val random: Random = Random.Default
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun prepare(channelLogin: String, token: String): WatchBeaconSetup = guarded(WatchBeaconSetup.Unavailable) {
        val login = channelLogin.trim().lowercase()
        if (!LOGIN.matches(login) || token.isBlank()) return@guarded WatchBeaconSetup.Unavailable
        val variables = buildJsonObject {
            put("login", login)
            put("playerType", PLAYER_TYPE)
            put("platform", PLATFORM)
        }
        val reply = transport.signedIn(token, ACCESS_TOKEN_QUERY, variables) as? GqlReply.Data
            ?: return@guarded WatchBeaconSetup.Unavailable
        val access = reply.data.obj("streamPlaybackAccessToken") ?: return@guarded WatchBeaconSetup.Unavailable
        val value = access.str("value") ?: return@guarded WatchBeaconSetup.Unavailable
        val signature = access.str("signature") ?: return@guarded WatchBeaconSetup.Unavailable
        if (!boundToViewer(value)) return@guarded WatchBeaconSetup.Anonymous
        val master = fetchText("$USHER/$login.m3u8") {
            parameter("sig", signature)
            parameter("token", value)
            parameter("allow_source", "true")
            parameter("allow_audio_only", "true")
            parameter("platform", PLATFORM)
            parameter("player_backend", "mediaplayer")
            parameter("p", random.nextInt(0, 10_000_000).toString())
            parameter("play_session_id", playSessionId())
        } ?: return@guarded WatchBeaconSetup.Unavailable
        val variant = TwitchHlsPlaylist.parseMaster(master)?.variants
            ?.filter { it.url.startsWith("https://") && OutboundUrlPolicy.isFetchAllowed(it.url) }
            ?.minByOrNull { it.bandwidth }
            ?: return@guarded WatchBeaconSetup.Unavailable
        WatchBeaconSetup.Ready(WatchBeacon(login, variant.url))
    }

    suspend fun ping(beacon: WatchBeacon): Boolean = guarded(false) {
        val playlist = fetchText(beacon.mediaPlaylistUrl) {} ?: return@guarded false
        val segment = WatchBeaconPlaylist.lastSegment(playlist)
            ?.takeIf { it.startsWith("https://") && OutboundUrlPolicy.isFetchAllowed(it) }
            ?: return@guarded false
        withTimeout(TIMEOUT_MS) {
            httpClient.prepareRequest(segment) { method = HttpMethod.Head }.execute { it.status == HttpStatusCode.OK }
        }
    }

    private fun boundToViewer(value: String): Boolean {
        val claims = runCatching { json.parseToJsonElement(value) as? JsonObject }.getOrNull() ?: return false
        val userId = runCatching { claims["user_id"]?.jsonPrimitive?.contentOrNull }.getOrNull()
        return !userId.isNullOrBlank()
    }

    private suspend fun fetchText(url: String, configure: HttpRequestBuilder.() -> Unit): String? =
        withTimeout(TIMEOUT_MS) {
            httpClient.prepareGet(url) {
                header("Client-Id", WEB_CLIENT_ID)
                configure()
            }.execute { response ->
                if (response.status != HttpStatusCode.OK) return@execute null
                response.bodyAsChannel().readRemaining(MAX_PLAYLIST_BYTES + 1).readByteArray()
                    .takeIf { it.size <= MAX_PLAYLIST_BYTES }
                    ?.decodeToString()
            }
        }

    private fun playSessionId(): String = buildString { repeat(32) { append(HEX[random.nextInt(16)]) } }

    private suspend fun <T> guarded(fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("Watch beacon failed: ${e::class.simpleName}", tag = TAG)
        fallback
    }

    private companion object {
        const val TAG = "WatchBeacon"
        const val USHER = "https://usher.ttvnw.net/api/channel/hls"
        const val WEB_CLIENT_ID = "kimne78kx3ncx6brgo4mv6wki5h1ko"
        const val PLAYER_TYPE = "site"
        const val PLATFORM = "web"
        const val TIMEOUT_MS = 10_000L
        const val MAX_PLAYLIST_BYTES = 256_000L
        const val HEX = "0123456789abcdef"
        val LOGIN = Regex("^[a-z0-9_]{1,25}$")
        const val ACCESS_TOKEN_QUERY =
            "query ChatoneWatchAccess(\$login: String!, \$playerType: String!, \$platform: String!) { " +
                "streamPlaybackAccessToken(channelName: \$login, params: {platform: \$platform, " +
                "playerBackend: \"mediaplayer\", playerType: \$playerType}) { value signature } }"
    }
}

internal object WatchBeaconPlaylist {
    fun lastSegment(playlist: String): String? = playlist.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .lastOrNull()
}
