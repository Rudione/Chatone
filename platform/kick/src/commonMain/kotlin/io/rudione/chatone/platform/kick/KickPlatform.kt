package io.rudione.chatone.platform.kick

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformDescriptor
import io.rudione.chatone.domain.platform.PlatformFeature
import io.rudione.chatone.domain.platform.StreamingPlatform
import io.rudione.chatone.domain.platform.channel.ChannelDirectory
import io.rudione.chatone.domain.platform.channel.ChannelLocator
import io.rudione.chatone.domain.platform.chat.ChatGateway
import io.rudione.chatone.domain.platform.auth.AccountAuthenticator
import io.rudione.chatone.domain.platform.auth.AccessTokens
import io.rudione.chatone.domain.platform.chat.ChatSender
import io.rudione.chatone.domain.platform.moderation.ChatModeration
import io.rudione.chatone.domain.platform.rewards.ChannelRewards
import io.rudione.chatone.platform.kick.api.KickRewardsApi
import io.rudione.chatone.platform.kick.rewards.KickRewards
import io.rudione.chatone.platform.kick.api.KickPublicApi
import io.rudione.chatone.platform.kick.chat.KickChatSender
import io.rudione.chatone.platform.kick.chat.KickSendLimiter
import io.rudione.chatone.platform.kick.moderation.KickModeration
import io.rudione.chatone.domain.platform.emote.EmoteCatalog
import io.rudione.chatone.platform.kick.auth.KickAuthenticator
import io.rudione.chatone.domain.platform.playback.PlaybackLocator
import io.rudione.chatone.platform.kick.chat.KickEmoteCatalog
import io.rudione.chatone.platform.kick.channel.KickPlaybackLocator
import io.rudione.chatone.platform.kick.api.KickHttp
import io.rudione.chatone.platform.kick.api.KickWebApi
import io.rudione.chatone.platform.kick.channel.KickChannelDirectory
import io.rudione.chatone.platform.kick.channel.KickChannelLocator
import io.rudione.chatone.platform.kick.channel.KickChannelResolver
import io.rudione.chatone.platform.kick.chat.KickChatGateway
import io.rudione.chatone.platform.kick.chat.KickEventMapper
import io.rudione.chatone.platform.kick.chat.KickMessageMapper
import io.rudione.chatone.platform.kick.realtime.KickRealtimeClient
import io.rudione.chatone.platform.kick.realtime.KtorRealtimeSocket
import io.rudione.chatone.util.network.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class KickPlatform private constructor(
    override val locator: ChannelLocator,
    override val directory: ChannelDirectory,
    override val chat: ChatGateway,
    override val playback: PlaybackLocator,
    override val emotes: EmoteCatalog,
    override val auth: AccountAuthenticator,
    override val sender: ChatSender,
    override val moderation: ChatModeration,
    override val rewards: ChannelRewards
) : StreamingPlatform {

    override val descriptor: PlatformDescriptor = DESCRIPTOR

    companion object {
        val DESCRIPTOR = PlatformDescriptor(
            id = PlatformId.Kick,
            displayName = "Kick",
            brandColor = 0xFF53FC18,
            features = setOf(
                PlatformFeature.ANONYMOUS_READ,
                PlatformFeature.RECENT_HISTORY,
                PlatformFeature.STREAM_PLAYBACK,
                PlatformFeature.SEND_MESSAGES,
                PlatformFeature.REPLIES,
                PlatformFeature.DELETE_MESSAGES,
                PlatformFeature.TIMEOUT_USERS,
                PlatformFeature.BAN_USERS
            ),
            maxMessageLength = 500
        )

        internal val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
        }

        @OptIn(ExperimentalUuidApi::class)
        fun create(
            httpClient: HttpClient,
            scope: CoroutineScope,
            networkMonitor: NetworkMonitor,
            tokens: AccessTokens,
            nowMs: () -> Long = { Clock.System.now().toEpochMilliseconds() }
        ): KickPlatform {
            val http = KickHttp(httpClient, json)
            val api = KickWebApi(http)
            val publicApi = KickPublicApi(http)
            val realtime = KickRealtimeClient(
                api = api,
                scope = scope,
                networkMonitor = networkMonitor,
                json = json,
                clientId = Uuid.random().toString(),
                openSocket = { url -> KtorRealtimeSocket(httpClient.webSocketSession(url)) }
            )
            val resolver = KickChannelResolver(api, scope, nowMs)
            val messages = KickMessageMapper(json, nowMs)
            val events = KickEventMapper(json, messages, nowMs)
            return KickPlatform(
                locator = KickChannelLocator(),
                directory = KickChannelDirectory(resolver),
                chat = KickChatGateway(resolver, api, realtime, messages, events, scope),
                playback = KickPlaybackLocator(resolver),
                emotes = KickEmoteCatalog(resolver, api),
                auth = KickAuthenticator(http, nowMs),
                sender = KickChatSender(resolver, publicApi, tokens, KickSendLimiter(nowMs)),
                moderation = KickModeration(resolver, publicApi, tokens),
                rewards = KickRewards(KickRewardsApi(http), tokens)
            )
        }
    }
}
