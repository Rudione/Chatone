package io.rudione.chatone.di

import io.rudione.chatone.data.platform.rewards.PlatformRewardQueue
import io.rudione.chatone.data.platform.rewards.RoutingRewardQueue
import io.rudione.chatone.data.platform.PlatformStreamManifestSource
import io.rudione.chatone.data.platform.TwitchOnlyAdBreakSource
import io.rudione.chatone.data.platform.TwitchOnlyWatchActivity
import io.rudione.chatone.util.system.isDesktopPlatform
import io.rudione.chatone.data.repository.UploaderPresetsRepository
import io.rudione.chatone.data.repository.UserEmotesGateway
import io.rudione.chatone.data.repository.UserEmotesRepository
import io.rudione.chatone.data.repository.AvailableBadgesGateway
import io.rudione.chatone.data.repository.AvailableBadgesRepository
import io.rudione.chatone.data.remote.BadgeTrackerClient
import io.rudione.chatone.presentation.laboratory.badges.LabBadgesViewModel
import io.rudione.chatone.data.repository.DropsGateway
import io.rudione.chatone.data.repository.DropsCatalogGateway
import io.rudione.chatone.data.repository.DropsCatalogRepository
import io.rudione.chatone.data.repository.DropsRepository
import io.rudione.chatone.data.remote.drops.DropsApi
import io.rudione.chatone.data.remote.drops.DropsCatalogApi
import io.rudione.chatone.data.remote.stream.WatchBeaconClient
import io.rudione.chatone.data.repository.RedemptionLogRepository
import io.rudione.chatone.domain.points.RedemptionLog
import io.rudione.chatone.data.repository.UploadHistoryRepository
import io.rudione.chatone.data.repository.WatchHistoryRepository
import io.rudione.chatone.presentation.profile.editor.ProfileEditorLauncher
import io.rudione.chatone.data.remote.TwitchChannelSettingsClient
import io.rudione.chatone.data.repository.BroadcastRepository
import io.rudione.chatone.data.repository.HelixBroadcastSnapshots
import io.rudione.chatone.data.repository.StreamUpdateFeed
import io.rudione.chatone.data.repository.HelixOwnStreamStatus
import io.rudione.chatone.data.repository.StreamerModeAutomation
import io.rudione.chatone.data.repository.AccountNicknameColors
import io.rudione.chatone.domain.streamer.OwnStreamStatus
import io.rudione.chatone.util.system.streamingAppProbe
import io.rudione.chatone.domain.broadcast.BroadcastGateway
import io.rudione.chatone.domain.broadcast.BroadcastSnapshotSource
import io.rudione.chatone.presentation.broadcast.StreamDashboardViewModel
import org.koin.dsl.bind
import io.rudione.chatone.presentation.auth.DeviceLoginViewModel
import io.rudione.chatone.presentation.media.ClipEditorViewModel
import io.rudione.chatone.presentation.unban.UnbanRequestsViewModel
import io.rudione.chatone.presentation.rewardqueue.RewardQueueViewModel
import io.rudione.chatone.presentation.drops.DropsViewModel
import io.rudione.chatone.data.remote.RewardQueueApi
import io.rudione.chatone.data.repository.RewardQueueGateway
import io.rudione.chatone.data.repository.RewardQueueRepository
import io.rudione.chatone.data.remote.UnbanRequestsApi
import io.rudione.chatone.data.repository.UnbanRequestsGateway
import io.rudione.chatone.data.repository.UnbanRequestsRepository
import io.rudione.chatone.domain.media.ReplayChatRenderer
import io.rudione.chatone.data.repository.ReplayChatRepository
import io.rudione.chatone.presentation.media.MediaViewerViewModel
import io.rudione.chatone.data.repository.MediaModerationRepository
import io.rudione.chatone.data.repository.ClipStudioRepository
import io.rudione.chatone.domain.media.MediaModeration
import io.rudione.chatone.domain.media.ClipStudio
import io.rudione.chatone.domain.media.MediaCatalog
import io.rudione.chatone.data.remote.TwitchMediaClient
import io.rudione.chatone.data.download.HlsSourceVariants
import io.rudione.chatone.data.download.MediaDownloadRepository
import io.rudione.chatone.data.download.VodVariantSource
import io.rudione.chatone.data.repository.MediaResumeRepository
import io.rudione.chatone.domain.download.MediaDownloads
import io.rudione.chatone.domain.media.MediaResume
import io.rudione.chatone.domain.media.MediaSourceVariants
import io.rudione.chatone.presentation.laboratory.downloads.LabDownloadsViewModel
import io.rudione.chatone.presentation.profile.PageNavigator
import io.rudione.chatone.util.platform.currentFormFactor
import io.rudione.chatone.presentation.profile.editor.ProfileEditorViewModel
import io.rudione.chatone.domain.profile.ChannelProfileSource
import io.rudione.chatone.data.remote.TwitchChannelProfileClient
import io.rudione.chatone.data.remote.TwitchVanityClient
import io.rudione.chatone.data.remote.emote.SevenTvVanityClient
import io.rudione.chatone.domain.profile.ProfileVanityGateway
import io.rudione.chatone.data.repository.ProfileVanityRepository
import io.rudione.chatone.presentation.profile.ChannelProfileViewModel
import io.rudione.chatone.data.remote.TwitchWatchClient
import io.rudione.chatone.data.remote.ViewerGqlTransport
import io.rudione.chatone.data.remote.WhisperThreadsApi
import io.rudione.chatone.data.repository.MinuteWatchedReporter
import io.rudione.chatone.data.repository.WatchStreakRepository
import io.rudione.chatone.domain.points.WatchActivitySink
import io.rudione.chatone.domain.points.WatchStreakSource
import io.rudione.chatone.data.repository.ViewerSessionProvider
import io.rudione.chatone.data.remote.TwitchFollowsClient
import io.rudione.chatone.domain.follow.FollowedChannelsSource
import io.rudione.chatone.domain.follow.FollowedChannelsSources
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.data.repository.FollowedChannelsRepository
import io.rudione.chatone.util.concurrent.IoDispatcher
import io.rudione.chatone.util.settings.appSettings
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import io.rudione.chatone.data.auth.LoginSiteResolver
import io.rudione.chatone.data.remote.AiAssistantClient
import io.rudione.chatone.data.remote.BadgeHqClient
import io.rudione.chatone.data.remote.CommunityBadgeClient
import io.rudione.chatone.data.repository.ProfileBadgeRepository
import io.rudione.chatone.data.remote.BestLogsClient
import io.rudione.chatone.data.remote.ImageUploaderClient
import io.rudione.chatone.data.remote.IvrApiClient
import io.rudione.chatone.data.remote.OllamaClient
import io.rudione.chatone.data.remote.TwitchChatterFameClient
import io.rudione.chatone.data.remote.RecentMessagesClient
import io.rudione.chatone.data.chat.core.ChatCore
import io.rudione.chatone.data.chat.core.ChatFeed
import io.rudione.chatone.data.chat.core.HistoryGapFiller
import io.rudione.chatone.data.remote.RolesTvClient
import io.rudione.chatone.data.remote.TranslationClient
import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.remote.TwitchBadgeGqlClient
import io.rudione.chatone.data.remote.TwitchDeviceAuthClient
import io.rudione.chatone.util.network.NetworkMonitor
import io.rudione.chatone.data.remote.TwitchIrcClient
import io.rudione.chatone.data.remote.TwitchPubSubClient
import io.rudione.chatone.data.remote.TwitchEventSubClient
import io.rudione.chatone.data.remote.TwitchGqlClient
import io.rudione.chatone.data.remote.emote.BttvApiClient
import io.rudione.chatone.data.remote.emote.FfzApiClient
import io.rudione.chatone.data.remote.emote.PersonalSetExtractor
import io.rudione.chatone.data.remote.emote.SevenTvApiClient
import io.rudione.chatone.data.remote.emote.SevenTvCosmeticsClient
import io.rudione.chatone.data.remote.emote.SevenTvEventApi
import io.rudione.chatone.data.repository.SevenTvLiveEmotes
import io.rudione.chatone.data.remote.gif.GiphyApiClient
import io.rudione.chatone.data.repository.AuthRepository
import io.rudione.chatone.data.repository.AuthRepositoryImpl
import io.rudione.chatone.data.repository.BadgeRepository
import io.rudione.chatone.data.repository.ChannelFolderRepository
import io.rudione.chatone.data.repository.ChatRepository
import io.rudione.chatone.data.repository.AutoModHub
import io.rudione.chatone.data.remote.TwitchAutoModSocket
import io.rudione.chatone.data.repository.ChannelUnbanGateway
import io.rudione.chatone.data.repository.ChannelUnbanRepository
import io.rudione.chatone.data.repository.ChannelBanGateway
import io.rudione.chatone.data.repository.ChannelBanRepository
import io.rudione.chatone.data.repository.ChannelRoleGateway
import io.rudione.chatone.presentation.screenchat.ScreenChatController
import io.rudione.chatone.data.repository.ChannelRoleRepository
import io.rudione.chatone.data.repository.ChannelFollowRepository
import io.rudione.chatone.domain.follow.ChannelFollowGateway
import io.rudione.chatone.data.repository.ChatRepositoryImpl
import io.rudione.chatone.data.repository.AutomodRepository
import io.rudione.chatone.data.repository.EmoteRepository
import io.rudione.chatone.data.repository.UserNoteRepository
import io.rudione.chatone.domain.usecase.*
import io.rudione.chatone.presentation.auth.AuthViewModel
import io.rudione.chatone.presentation.chat.ChatViewModel
import io.rudione.chatone.presentation.chat.multichat.ChatPanelManager
import io.rudione.chatone.presentation.chat.multichat.PanelPersistence
import io.rudione.chatone.presentation.chat.multichat.PanelLifecycleSync
import io.rudione.chatone.data.repository.AccountManager
import io.rudione.chatone.presentation.account.AccountListLoader
import io.rudione.chatone.presentation.account.AccountSwitchCoordinator
import io.rudione.chatone.data.remote.proxy.HttpClientFactory
import io.rudione.chatone.data.remote.proxy.IrcConnectionFactory
import io.rudione.chatone.data.remote.proxy.buildHttpClientWithProxy
import io.rudione.chatone.presentation.main.MainViewModel
import io.rudione.chatone.presentation.settings.SettingsViewModel
import io.rudione.chatone.data.repository.MentionRepository
import io.rudione.chatone.data.repository.SidebarLayoutRepository
import io.rudione.chatone.data.repository.StreamPlayerPreferencesRepository
import io.rudione.chatone.data.remote.stream.TwitchAdBreakResolver
import io.rudione.chatone.data.remote.stream.TwitchPlaybackClient
import io.rudione.chatone.data.repository.AccountAgeRepository
import io.rudione.chatone.data.repository.AiAssistantController
import io.rudione.chatone.data.repository.AiChatScanner
import io.rudione.chatone.data.repository.ChatMessageScaleRepository
import io.rudione.chatone.data.repository.EnrichedPersonalEmoteBackfiller
import io.rudione.chatone.data.repository.AccountTokenKeeper
import io.rudione.chatone.data.repository.DeviceLoginController
import io.rudione.chatone.data.repository.FirstPartyDeviceAuthController
import io.rudione.chatone.data.repository.GifRepository
import io.rudione.chatone.data.repository.MentionMuteRepository
import io.rudione.chatone.data.repository.MentionReadRepository
import io.rudione.chatone.domain.mention.MentionReadStore
import io.rudione.chatone.data.repository.MessagePersistenceQueue
import io.rudione.chatone.data.repository.ModelDownloadRepository
import io.rudione.chatone.data.repository.ModerationAuthStore
import io.rudione.chatone.data.repository.ModerationHistoryRepository
import io.rudione.chatone.data.repository.MultiAccountConnectionRegistry
import io.rudione.chatone.data.repository.NicknameRepository
import io.rudione.chatone.data.repository.LiveStreamsBoard
import io.rudione.chatone.data.repository.RecentChannelsRepository
import io.rudione.chatone.data.repository.RemoteEntitlementsRepository
import io.rudione.chatone.data.repository.StreamerModeController
import io.rudione.chatone.data.repository.ThirdPartyBadgeRepository
import io.rudione.chatone.data.repository.WebLoginController
import io.rudione.chatone.domain.entitlements.EntitlementsRepository
import io.rudione.chatone.domain.entitlements.HasFeatureUseCase
import io.rudione.chatone.domain.entitlements.RefreshEntitlementsUseCase
import io.rudione.chatone.domain.entitlements.ResolveUserPerksUseCase
import io.rudione.chatone.domain.stream.StreamAdBreakSource
import io.rudione.chatone.domain.stream.StreamManifestSource
import io.rudione.chatone.presentation.account.AccountActions
import io.rudione.chatone.presentation.account.AccountFlowGlue
import io.rudione.chatone.presentation.account.AccountInitializer
import io.rudione.chatone.presentation.account.AccountMigration
import io.rudione.chatone.presentation.stream.StreamPlayerViewModel
import io.rudione.chatone.presentation.account.AccountSettingsExporter
import io.rudione.chatone.presentation.account.AccountStateRefresher
import io.rudione.chatone.presentation.account.PerAccountSettingsLoader
import io.rudione.chatone.presentation.chat.TranslationStore
import io.rudione.chatone.presentation.chat.multichat.ChatViewModelPerPanelFactory
import io.rudione.chatone.presentation.chat.multichat.PanelEventBus
import io.rudione.chatone.presentation.chat.multichat.PanelMessageDispatcher
import io.rudione.chatone.presentation.chat.multichat.PanelMessageInputBus
import io.rudione.chatone.presentation.chat.multichat.PanelViewModelStoreRegistry
import io.rudione.chatone.presentation.settings.SettingsNavigator
import io.rudione.chatone.presentation.startup.LaunchReadiness
import io.rudione.chatone.presentation.theme.CustomThemeManager
import io.rudione.chatone.util.media.AppImageLoaderInstaller
import io.rudione.chatone.util.settings.AppConfig
import kotlinx.coroutines.CoroutineScope
import chatone.composeapp.generated.resources.Res
import io.rudione.chatone.data.repository.ForbiddenWordsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import io.rudione.chatone.data.sound.AudioDecoder
import io.rudione.chatone.data.sound.BuiltInSounds
import io.rudione.chatone.data.sound.LocalSoundFileStore
import io.rudione.chatone.data.sound.MentionSoundRepository
import io.rudione.chatone.data.sound.SettingsMentionPrefs
import io.rudione.chatone.data.sound.SoundFileStore
import io.rudione.chatone.data.sound.SoundImporter
import io.rudione.chatone.data.sound.soundsRootDirectory
import io.rudione.chatone.domain.sound.MentionSoundService
import io.rudione.chatone.presentation.settings.sound.MentionSoundViewModel
import io.rudione.chatone.util.media.NotificationSoundPlayer
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import io.rudione.chatone.domain.ai.AiConsentStore

val IoScopeQualifier = named("io-scope")
val UntrustedContentClientQualifier = named("untrusted-content")

val networkModule = module {
    single {
        HttpClient {
            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                })
            }
            install(Logging) {
                logger = object : Logger {
                    override fun log(message: String) {
                        Napier.v(message, tag = "HTTP")
                    }
                }
                level = LogLevel.NONE
            }
            install(WebSockets)
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = 60_000
                socketTimeoutMillis = 30_000
            }
            followRedirects = true
        }
    }

    single(UntrustedContentClientQualifier) {
        buildHttpClientWithProxy(proxy = null, blockPrivateNetworks = true)
    }

    single {
        TwitchApiClient(
            httpClient = get(),
            clientId = AppConfig.TWITCH_CLIENT_ID
        )
    }

    single {
        CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    single(IoScopeQualifier) {
        CoroutineScope(SupervisorJob() + IoDispatcher)
    }

    single { NetworkMonitor(get(IoScopeQualifier)) }
    single { ForbiddenWordsRepository(scope = get()) { Res.readBytes(ForbiddenWordsRepository.DICTIONARY_FILE) } }

    single { HistoryGapFiller(history = get()) }
    single { ChatCore(scope = get(IoScopeQualifier), filler = get<HistoryGapFiller>()) }
    single<ChatFeed> { get<ChatCore>() }

    single {
        TwitchIrcClient(
            httpClient = get(),
            scope = get(IoScopeQualifier),
            networkMonitor = get(),
            inbound = get<ChatCore>()
        )
    }

    single {
        val moderationAuth: ModerationAuthStore = get()
        val scope: CoroutineScope = get(IoScopeQualifier)
        TwitchPubSubClient(
            httpClient = get(),
            scope = scope,
            channelEventsToken = moderationAuth::resolveToken,
            networkMonitor = get()
        ).also { client ->
            scope.launch { moderationAuth.identity.drop(1).collect { client.refreshTokens() } }
        }
    }
    single {
        TwitchEventSubClient(
            httpClient = get(),
            apiClient = get(),
            scope = get(IoScopeQualifier),
            networkMonitor = get()
        )
    }
    single { TwitchAutoModSocket(httpClient = get(), apiClient = get(), scope = get(IoScopeQualifier), networkMonitor = get()) }
    single { AutoModHub(socket = get(), apiClient = get(), sessions = get(), scope = get(IoScopeQualifier)) }
    single { UnbanRequestsApi(httpClient = get(), clientId = AppConfig.TWITCH_CLIENT_ID, gql = get()) }
    single { RewardQueueApi(gql = get()) }
    single { DropsApi(gql = get()) }
    single<DropsGateway> { DropsRepository(api = get(), sessions = get(), pubSub = get(), scope = get(IoScopeQualifier)) }
    single { DropsCatalogApi(gql = get()) }
    single<DropsCatalogGateway> {
        DropsCatalogRepository(api = get(), claims = get(), sessions = get(), pubSub = get(), scope = get(IoScopeQualifier))
    }
    single { RewardQueueRepository(api = get(), pubSub = get(), sessions = get(), scope = get(IoScopeQualifier)) }
    single<RewardQueueGateway> {
        RoutingRewardQueue(
            twitch = get<RewardQueueRepository>(),
            platforms = PlatformRewardQueue(registry = get(), accounts = get()),
            scope = get(IoScopeQualifier)
        )
    }
    single<UnbanRequestsGateway> {
        UnbanRequestsRepository(
            api = get(),
            helix = get(),
            gql = get(),
            ivr = get(),
            sessions = get(),
            hub = get(),
            scope = get(IoScopeQualifier)
        )
    }
    single { ImageUploaderClient(httpClient = get()) }
    single { MentionMuteRepository() }
    single<SoundFileStore> { LocalSoundFileStore(soundsRootDirectory(), IoDispatcher) }
    single { AudioDecoder(files = get()) }
    single { BuiltInSounds(files = get()) { Res.readBytes(MENTION_TAG_SOUND_FILE) } }
    single { SoundImporter(files = get(), decoder = get()) }
    single {
        MentionSoundRepository(
            settings = get(),
            files = get(),
            builtIns = get(),
            importer = get(),
            decoder = get(),
            scope = get(IoScopeQualifier),
            now = { Clock.System.now().toEpochMilliseconds() },
            reloads = SettingsViewModel.changeBroadcast.filter { it < 0 }.map { }
        )
    }
    single {
        val streamerMode = get<StreamerModeController>()
        MentionSoundService(
            source = get<MentionSoundRepository>(),
            output = NotificationSoundPlayer,
            prefs = SettingsMentionPrefs(get()),
            scope = get(IoScopeQualifier),
            now = { Clock.System.now().toEpochMilliseconds() },
            gate = { streamerMode.state.value.mentionSoundsMuted }
        )
    }

    single { RecentMessagesClient(httpClient = get()) }
    single { BestLogsClient(httpClient = get()) }
    single { TwitchChatterFameClient(httpClient = get()) }
    single { RolesTvClient(httpClient = get()) }
    single { BadgeHqClient(httpClient = get()) }
    single { BadgeTrackerClient(httpClient = get()) }
    single<AvailableBadgesGateway> { AvailableBadgesRepository(tracker = get(), badgeHq = get(), sessions = get()) }
    single { CommunityBadgeClient(httpClient = get()) }
    single { ProfileBadgeRepository(badgeHq = get(), community = get()) }
    single { MentionRepository(get()) }

    single { SevenTvApiClient(httpClient = get()) }
    single { BttvApiClient(httpClient = get()) }
    single { FfzApiClient(httpClient = get()) }
    single { GiphyApiClient(httpClient = get()) }

    single { SevenTvCosmeticsClient(httpClient = get(), scope = get(IoScopeQualifier)) }
    single { SevenTvEventApi(httpClient = get(), scope = get(IoScopeQualifier), networkMonitor = get()) }
    single { SevenTvLiveEmotes(source = get<SevenTvEventApi>(), emotes = get(), scope = get(IoScopeQualifier)) }

    single { TranslationClient(httpClient = get()) }
    single { TranslationStore(client = get()) }
    single { TwitchGqlClient(httpClient = get()) }
    single {
        ModerationAuthStore(
            settings = get(),
            gqlClient = get(),
            accountManager = get(),
            scope = get()
        )
    }
    single<ChannelBanGateway> { ChannelBanRepository(helix = get()) }
    single<ChannelUnbanGateway> { ChannelUnbanRepository(helix = get(), auth = get()) }
    single<ChannelRoleGateway> {
        ChannelRoleRepository(
            helix = get(),
            gql = get(),
            moderationAuth = get()
        )
    }
    single { ViewerGqlTransport(httpClient = get()) }
    single { WhisperThreadsApi(gql = get()) }
    single { ViewerSessionProvider(accountManager = get(), authRepository = get(), moderationAuth = get()) }
    single {
        TwitchFollowsClient(httpClient = get(), transport = get(), helixClientId = AppConfig.TWITCH_CLIENT_ID)
    }
    single<FollowedChannelsSource> { FollowedChannelsRepository(client = get(), sessions = get()) }
    single { FollowedChannelsSources(mapOf(PlatformId.Twitch to get<FollowedChannelsSource>())) }
    single<ChannelProfileSource> { TwitchChannelProfileClient(transport = get()) }
    single { PageNavigator(isSupported = currentFormFactor().isHandheld) }
    single { ProfileEditorLauncher() }
    single { TwitchMediaClient(transport = get()) } bind MediaCatalog::class
    single { VodVariantSource(httpClient = get()) }
    single<MediaSourceVariants> { HlsSourceVariants(variants = get()) }
    single<MediaResume> { MediaResumeRepository(settings = get()) }
    single<MediaDownloads> {
        MediaDownloadRepository(httpClient = get(), variants = get(), catalog = get(), platform = get(), scope = get(IoScopeQualifier))
    }
    single<ReplayChatRenderer> {
        ReplayChatRepository(emoteRepository = get(), badgeRepository = get(), cosmetics = get(), sessions = get())
    }
    single<ClipStudio> { ClipStudioRepository(gql = get(), transport = get(), media = get(), sessions = get()) }
    single<MediaModeration> { MediaModerationRepository(helix = get(), sessions = get()) }
    single { TwitchVanityClient(transport = get(), gql = get()) }
    single { TwitchChannelSettingsClient(httpClient = get(), clientId = AppConfig.TWITCH_CLIENT_ID) }
    single<BroadcastSnapshotSource> { HelixBroadcastSnapshots(sessions = get(), client = get()) }
    single {
        val streamerMode = get<StreamerModeController>()
        StreamUpdateFeed(
            events = get<TwitchPubSubClient>().events,
            snapshots = get(),
            scope = get(IoScopeQualifier),
            refreshEnabled = { streamerMode.state.value.streamUpdatesShown }
        )
    }
    single<BroadcastGateway> {
        BroadcastRepository(sessions = get(), client = get(), helix = get(), board = get(), feed = get())
    }
    single { SevenTvVanityClient(httpClient = get()) }
    single<ProfileVanityGateway> {
        ProfileVanityRepository(
            sessions = get(),
            twitch = get(),
            helix = get(),
            sevenTv = get(),
            cosmetics = get(),
            settings = get(),
            channel = get()
        )
    }
    single<ChannelFollowGateway> {
        ChannelFollowRepository(
            gql = get(),
            accountManager = get(),
            authRepository = get(),
            moderationAuth = get()
        )
    }
    single { TwitchDeviceAuthClient(httpClient = get()) }
    single {
        FirstPartyDeviceAuthController(
            deviceAuthClient = get(),
            moderationAuthStore = get(),
            scope = get()
        )
    }
    single {
        DeviceLoginController(
            deviceAuthClient = get(),
            authRepository = get(),
            accountManager = get(),
            rights = get(),
            scope = get()
        )
    }
    single { AccountTokenKeeper(authRepository = get(), scope = get()) }
    single { LoginSiteResolver(httpClient = get()) }
    single {
        WebLoginController(
            authRepository = get(),
            deviceAuthController = get(),
            moderationAuthStore = get(),
            siteResolver = get(),
            returnChannel = get(),
            scope = get()
        )
    }
    single { StreamerModeController(settings = get()) }
    single { AccountNicknameColors(auth = get(), api = get(), scope = get(IoScopeQualifier)) }
    single<OwnStreamStatus> { HelixOwnStreamStatus(sessions = get(), api = get(), board = get()) }
    single {
        StreamerModeAutomation(
            controller = get(),
            probe = streamingAppProbe(),
            ownStream = get(),
            scope = get(IoScopeQualifier)
        )
    }
    single { AiConsentStore(settings = get()) }
    single { AiAssistantClient(httpClient = get(), consent = get<AiConsentStore>()) }
    single { OllamaClient(httpClient = get()) }
    single { AiAssistantController(settings = get()) }
    single { AiChatScanner(client = get(), controller = get()) }
    single(createdAtStart = true) {
        ModelDownloadRepository(
            ollama = get(),
            settings = get(),
            scope = get(IoScopeQualifier)
        )
    }
}

expect val databaseModule: Module

val repositoryModule = module {
    single<AuthRepository> {
        AuthRepositoryImpl(
            apiClient = get(),
            database = get(),
            clientId = AppConfig.TWITCH_CLIENT_ID,
            deviceAuth = get()
        )
    }

    single<ChatRepository> {
        ChatRepositoryImpl(
            ircClient = get(),
            apiClient = get(),
            database = get()
        )
    }

    single {
        EmoteRepository(
            sevenTvApi = get(),
            bttvApi = get(),
            ffzApi = get()
        )
    }

    single {
        BadgeRepository(
            apiClient = get(),
            gqlBadges = TwitchBadgeGqlClient(httpClient = get())
        )
    }

    single {
        GifRepository(
            giphyApi = get(),
            settings = get(),
            channelConfigs = get<TwitchGqlClient>()
        )
    }

    single {
        ChannelFolderRepository(
            database = get()
        )
    }

    single {
        UserNoteRepository(
            database = get()
        )
    }

    single {
        ModerationHistoryRepository(
            gqlClient = get(),
            authStore = get()
        )
    }

    single {
        MessagePersistenceQueue(
            chatRepository = get(),
            scope = get(IoScopeQualifier)
        ).also { it.start() }
    }

    single {
        NicknameRepository(
            database = get()
        )
    }

    single {
        ThirdPartyBadgeRepository(
            httpClient = get()
        )
    }

    single {
        IvrApiClient(
            httpClient = get()
        )
    }

    single<EntitlementsRepository> {
        RemoteEntitlementsRepository(
            httpClient = get()
        )
    }
    single { RefreshEntitlementsUseCase(repository = get()) }
    single { ResolveUserPerksUseCase(repository = get()) }
    single { HasFeatureUseCase(resolvePerks = get()) }

    single {
        AutomodRepository(
            database = get()
        )
    }

    single {
        AccountAgeRepository(
            apiClient = get(),
            scope = get(IoScopeQualifier)
        )
    }
}

val useCaseModule = module {
    singleOf(::AuthenticateWithTokenUseCase)
    singleOf(::GetAccountsUseCase)
    singleOf(::DeleteAccountUseCase)
    singleOf(::ValidateTokenUseCase)
    singleOf(::GetFirstValidAccountUseCase)
    singleOf(::ConnectChatUseCase)
    singleOf(::DisconnectChatUseCase)
    singleOf(::JoinChannelUseCase)
    singleOf(::PartChannelUseCase)
    singleOf(::SendMessageUseCase)
    singleOf(::SearchChannelsUseCase)
    singleOf(::GetChannelInfoUseCase)
    singleOf(::ObserveModelDownloadsUseCase)
    singleOf(::DownloadModelUseCase)
    singleOf(::CancelModelDownloadUseCase)
    singleOf(::RetryModelDownloadUseCase)
    singleOf(::ListInstalledModelsUseCase)
    singleOf(::DeleteModelUseCase)
}

val appModule = module {
    single { CustomThemeManager() }
    single { LaunchReadiness() }
    single { ChatPanelManager() }
    single { AccountManager(settings = get()) }
    single { AppImageLoaderInstaller(accountManager = get(), scope = get()) }
    single { PanelPersistence(settings = get()) }
    single { AccountListLoader(authRepository = get()) }
    single { HttpClientFactory(accountManager = get()) }
    single { PanelLifecycleSync(ircClient = get(), scope = get()) }
    single { PanelViewModelStoreRegistry() }
    single {
        AccountActions(
            authRepository = get(),
            accountManager = get(),
            moderationAuthStore = get(),
            switchCoordinator = get(),
            scope = get()
        )
    }
    single { PanelEventBus() }
    single {
        PersonalSetExtractor(
            httpClient = get()
        )
    }
    single {
        EnrichedPersonalEmoteBackfiller(
            emoteRepository = get(),
            extractor = get(),
            scope = get(IoScopeQualifier)
        )
    }
    single { PerAccountSettingsLoader(accountManager = get()) }
    single {
        AccountStateRefresher(
            authRepository = get(),
            accountManager = get(),
            scope = get()
        )
    }
    single {
        AccountInitializer(
            authRepository = get(),
            accountManager = get(),
            scope = get()
        )
    }
    single {
        AccountFlowGlue(
            authRepository = get(),
            accountManager = get()
        )
    }
    single { PanelMessageInputBus() }
    single {
        AccountMigration(
            authRepository = get(),
            accountManager = get(),
            scope = get()
        )
    }
    single {
        IrcConnectionFactory(
            httpClientFactory = get(),
            accountManager = get(),
            scope = get(IoScopeQualifier),
            networkMonitor = get()
        )
    }
    single {
        MultiAccountConnectionRegistry(
            ircFactory = get(),
            accountManager = get(),
            scope = get()
        )
    }
    single {
        AccountSwitchCoordinator(
            accountManager = get(),
            ircClient = get(),
            pubSubClient = get(),
            eventSubClient = get(),
            emoteRepository = get(),
            perAccountSettings = get(),
            scope = get()
        )
    }
    single {
        AccountSettingsExporter(
            accountManager = get()
        )
    }
    single { PanelMessageDispatcher() }
    single { ChatViewModelPerPanelFactory() }
}

val settingsModule = module {
    single { appSettings() }
    single { SidebarLayoutRepository(settings = get()) }
    single { WatchHistoryRepository(settings = get(), database = get(), scope = get(IoScopeQualifier)) }
    single { UploadHistoryRepository(database = get(), scope = get(IoScopeQualifier)) }
    single { UploaderPresetsRepository(database = get()) }
    single { ChatMessageScaleRepository(settings = get()) }
    single<MentionReadStore> { MentionReadRepository(settings = get()) }
    single { RecentChannelsRepository(settings = get()) }
    single { LiveStreamsBoard() }
    single<UserEmotesGateway> { UserEmotesRepository(apiClient = get()) }
    single<RedemptionLog> { RedemptionLogRepository(settings = get()) }
    single { SettingsNavigator() }
    single { ScreenChatController(settings = get()) }
}

val viewModelModule = module {
    viewModelOf(::AuthViewModel)
    viewModel {
        ChatViewModel(
            chatRepository = get(),
            emoteRepository = get(),
            badgeRepository = get(),
            recentMessagesClient = get(),
            chatFeed = get(),
            sendMessageUseCase = get(),
            joinChannelUseCase = get(),
            apiClient = get(),
            sevenTvCosmeticsClient = get(),
            sevenTvLiveEmotes = get(),
            automodRepository = get(),
            pubSubClient = get(),
            eventSubClient = get(),
            imageUploaderClient = get(),
            uploadHistory = get(),
            twitchGqlClient = get(),
            moderationAuthStore = get(),
            aiAssistantController = get(),
            aiChatScanner = get(),
            mentionMuteRepository = get(),
            messagePersistence = get(),
            persistedSettings = get(),
            accountAgeRepository = get(),
            channelRoleGateway = get(),
            gifRepository = get(),
            channelBanGateway = get(),
            channelUnbanGateway = get(),
            autoModHub = get(),
            liveStreamsBoard = get(),
            userEmotesGateway = get(),
            redemptionLog = get(),
            rewardQueue = get(),
            dropsGateway = get(),
            platformRegistry = get(),
            platformActions = get(),
            streamUpdates = get(),
            streamerMode = get()
        )
    }
    viewModel { SettingsViewModel(get(), get(), get()) }
    viewModel { MentionSoundViewModel(repository = get(), service = get(), now = { Clock.System.now().toEpochMilliseconds() }) }
    viewModelOf(::MainViewModel)
    viewModel { params -> ProfileEditorViewModel(channelLogin = params.getOrNull(), gateway = get()) }
    viewModel { params ->
        MediaViewerViewModel(
            target = params.get(),
            catalog = get(),
            studio = get(),
            moderation = get(),
            variants = get(),
            downloads = get(),
            resume = get(),
            playerPreferences = get(),
            replayChat = get(),
            factory = get()
        )
    }
    viewModel { LabDownloadsViewModel(downloads = get()) }
    viewModel { DeviceLoginViewModel(controller = get()) }
    viewModel { LabBadgesViewModel(gateway = get()) }
    viewModel { (channelId: String, channelLogin: String) ->
        RewardQueueViewModel(channelId = channelId, channelLogin = channelLogin, gateway = get())
    }
    viewModel { (channelId: String, channelLogin: String) ->
        StreamDashboardViewModel(channelId = channelId, channelLogin = channelLogin, gateway = get())
    }
    viewModel { (channelId: String, channelLogin: String) ->
        DropsViewModel(channelId = channelId, channelLogin = channelLogin, gateway = get(), catalog = get())
    }
    viewModel { (channelId: String, channelLogin: String) ->
        UnbanRequestsViewModel(
            channelId = channelId,
            channelLogin = channelLogin,
            gateway = get()
        )
    }
    viewModel { params ->
        ClipEditorViewModel(
            login = params.get(),
            origin = params.get(),
            profiles = get(),
            studio = get(),
            factory = get()
        )
    }
    viewModel { params ->
        ChannelProfileViewModel(
            login = params.get(),
            source = get(),
            follows = get(),
            sessions = get(),
            bestLogs = get(),
            badgeHq = get()
        )
    }
}

expect val platformStreamModule: Module

val streamModule = module {
    single { StreamPlayerPreferencesRepository(settings = get()) }
    single {
        val httpClientFactory = get<HttpClientFactory>()
        val accountManager = get<AccountManager>()
        TwitchPlaybackClient(
            httpClient = {
                httpClientFactory.forAccount(accountManager.activeAccountId.value)
            }
        )
    }
    single<StreamManifestSource> {
        val httpClientFactory = get<HttpClientFactory>()
        val accountManager = get<AccountManager>()
        PlatformStreamManifestSource(
            twitch = get<TwitchPlaybackClient>(),
            registry = get(),
            httpClient = { httpClientFactory.forAccount(accountManager.activeAccountId.value) }
        )
    }
    single<StreamAdBreakSource> { TwitchOnlyAdBreakSource(TwitchAdBreakResolver(client = get())) }
    single { TwitchWatchClient(httpClient = get(), transport = get()) }
    single { WatchBeaconClient(httpClient = get(), transport = get()) }
    single { WatchStreakRepository(client = get(), sessions = get()) }
    single<WatchStreakSource> { get<WatchStreakRepository>() }
    single<WatchActivitySink> {
        TwitchOnlyWatchActivity(
            MinuteWatchedReporter(client = get(), beacons = get(), sessions = get(), streaks = get(), scope = get(IoScopeQualifier))
        )
    }
    viewModel {
        StreamPlayerViewModel(
            manifestSource = get(),
            preferencesRepository = get(),
            engineFactory = get(),
            watchActivity = get(),
            localWatchActivity = if (isDesktopPlatform) WatchActivitySink.None else get<WatchHistoryRepository>()
        )
    }
}

fun appModules(): List<Module> = listOf(
    settingsModule,
    networkModule,
    databaseModule,
    repositoryModule,
    useCaseModule,
    viewModelModule,
    appModule,
    streamModule,
    platformStreamModule,
    notificationModule,
    platformBrowseModule,
    platformLoginReturnModule,
    streamingPlatformsModule
)

private const val MENTION_TAG_SOUND_FILE = "files/sounds/mention_tag.wav"
