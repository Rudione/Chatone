package io.rudione.chatone.presentation.main

import io.rudione.chatone.domain.model.platform
import io.rudione.chatone.data.repository.PlatformAccountRepository
import io.rudione.chatone.presentation.main.channels.PlatformTabsWatcher
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import io.rudione.chatone.data.remote.TwitchIrcClient
import chatone.composeapp.generated.resources.main_vm_search_failed
import chatone.composeapp.generated.resources.main_vm_failed_to_send_whisper
import chatone.composeapp.generated.resources.main_vm_failed_to_join
import chatone.composeapp.generated.resources.main_vm_failed_to_delete_account
import chatone.composeapp.generated.resources.main_vm_failed_to_connect
import io.rudione.chatone.presentation.text.uiText
import chatone.composeapp.generated.resources.token_stale_warning
import chatone.composeapp.generated.resources.Res
import io.rudione.chatone.domain.model.ChannelFolder
import io.rudione.chatone.domain.model.ChannelTab
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewModelScope
import com.russhwolf.settings.Settings
import io.github.aakira.napier.Napier
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.data.remote.emote.SevenTvEventApi
import io.rudione.chatone.domain.model.MentionEntry
import io.rudione.chatone.domain.model.TwitchAccount
import io.rudione.chatone.domain.model.WhisperConversation
import io.rudione.chatone.domain.model.WhisperMessage
import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.repository.LiveStreamsBoard
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.channel.ChannelProfile
import io.rudione.chatone.presentation.main.channels.AddChannelLookup
import io.rudione.chatone.presentation.main.channels.PlatformChannelMonitor
import io.rudione.chatone.presentation.main.whispers.WhisperSyncController
import io.rudione.chatone.data.remote.WhisperThreadsApi
import io.rudione.chatone.data.repository.ViewerSessionProvider
import chatone.composeapp.generated.resources.main_vm_channel_not_recognized
import io.rudione.chatone.data.repository.ChannelFolderRepository
import io.rudione.chatone.presentation.main.components.sidebar.FolderColors
import io.rudione.chatone.data.repository.ChatRepository
import io.rudione.chatone.data.repository.EmoteRepository
import io.rudione.chatone.data.remote.RecentMessagesClient
import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.data.repository.MentionRepository
import io.rudione.chatone.data.repository.MentionMuteRepository
import io.rudione.chatone.data.repository.SidebarLayoutRepository
import io.rudione.chatone.data.repository.LiveAlertsRepository
import io.rudione.chatone.data.repository.RecentChannelsRepository
import io.rudione.chatone.data.remote.TwitchLiveStatusClient
import io.rudione.chatone.domain.channel.ChannelSnapshot
import io.rudione.chatone.domain.model.RecentChannel
import io.rudione.chatone.data.repository.ThirdPartyBadgeRepository
import io.rudione.chatone.domain.model.HighlightRule
import io.rudione.chatone.domain.model.IrcEvent
import io.rudione.chatone.util.system.dismissSystemNotifications
import io.rudione.chatone.presentation.settings.SettingsSnapshot
import io.rudione.chatone.presentation.settings.SettingsViewModel
import io.rudione.chatone.util.system.AppRestarter
import io.rudione.chatone.domain.mention.MentionMatcher
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.util.Result
import io.rudione.chatone.util.settings.AppConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import io.rudione.chatone.domain.usecase.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class MainViewModel(
    private val getAccountsUseCase: GetAccountsUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase,
    private val searchChannelsUseCase: SearchChannelsUseCase,
    private val connectChatUseCase: ConnectChatUseCase,
    private val joinChannelUseCase: JoinChannelUseCase,
    private val chatRepository: ChatRepository,
    private val emoteRepository: EmoteRepository,
    private val sevenTvEventApi: SevenTvEventApi,
    private val channelFolderRepository: ChannelFolderRepository,
    private val apiClient: TwitchApiClient,
    private val mentionRepository: MentionRepository,
    private val recentMessagesClient: RecentMessagesClient,
    private val thirdPartyBadgeRepository: ThirdPartyBadgeRepository,
    private val sidebarLayoutRepository: SidebarLayoutRepository,
    private val liveAlertsRepository: LiveAlertsRepository,
    private val recentChannelsRepository: RecentChannelsRepository,
    private val liveStatusClient: TwitchLiveStatusClient,
    private val liveStreamsBoard: LiveStreamsBoard,
    private val platformRegistry: PlatformRegistry,
    private val platformAccounts: PlatformAccountRepository,
    whisperThreadsApi: WhisperThreadsApi,
    viewerSessions: ViewerSessionProvider
) : BaseViewModel<MainState, MainEvent, MainEffect>(MainState(platforms = platformRegistry.all.map { it.descriptor })) {

    private val settingsSnapshot = SettingsSnapshot(viewModelScope)

    private val whisperSync = WhisperSyncController(
        api = whisperThreadsApi,
        sessions = viewerSessions,
        helix = apiClient,
        scope = viewModelScope,
        view = object : WhisperSyncController.View {
            override val activeUserId: String? get() = state.value.activeWhisperUserId
            override val panelOpen: Boolean get() = state.value.showWhisperPanel
            override val conversations: List<WhisperConversation> get() = state.value.whisperConversations
            override fun apply(transform: (List<WhisperConversation>) -> List<WhisperConversation>) = update { current ->
                val next = transform(current.whisperConversations)
                current.copy(whisperConversations = next, totalUnreadWhispers = next.sumOf { it.unreadCount })
            }
        }
    )

    val mentionMuteRepository = MentionMuteRepository()

    private val platformChannels = PlatformChannelMonitor(platformRegistry)

    private val platformTabs = PlatformTabsWatcher(platformRegistry, viewModelScope)

    private val channelLookup = AddChannelLookup(platformRegistry, viewModelScope) { preview, loading ->
        update { it.copy(addChannelPreview = preview, isResolvingPreview = loading) }
    }

    companion object {
        private const val TAG = "MainViewModel"
        private const val KEY_OPEN_CHANNELS = "open_channels"
        private const val KEY_ACTIVE_CHANNEL = "active_channel"
        private const val KEY_FOLDERS = "folders"
        private const val KEY_UNFOLDERED_ORDER = "unfoldered_order_v2"
        private const val KEY_WARNED_SCOPES = "warned_missing_scopes"
        private const val LIVE_POLL_INTERVAL_MS = 60_000L
        private const val HELIX_STREAMS_BATCH = 100
    }

    private val settings = Settings()

    init {
        restoreSidebarLayout()
        viewModelScope.launch {
            chatRepository.connectionState.collect { connection ->
                update { it.copy(isConnected = connection is TwitchIrcClient.ConnectionState.Connected, connectionState = connection) }
            }
        }
        subscribeToEvents()
        loadAccounts()
        restoreRecentChannels()
        restoreSavedChannels()
        restoreActiveRecentChannel()
        restoreFolders()
        observeWhispers()
        whisperSync.start()
        observeLiveMentions()
        observePlatformTabs()
        observeLiveAlertChannels()
        startLiveStatusPolling()
        loadPersistedMentions()
    }

    override suspend fun onEvent(event: MainEvent) {
        when (event) {
            MainEvent.ToggleSidebar -> update { it.copy(sidebarExpanded = !it.sidebarExpanded) }
            MainEvent.CloseSidebar -> update { it.copy(sidebarExpanded = false) }
            MainEvent.OpenSidebar -> update {
                if (it.sidebarExpanded) it else it.copy(
                    sidebarExpanded = true
                )
            }

            MainEvent.ToggleSidebarCollapsed -> {
                val collapsed = !state.value.sidebarCollapsed
                update { it.copy(sidebarCollapsed = collapsed) }
                sidebarLayoutRepository.saveCollapsed(collapsed)
            }

            is MainEvent.SetSidebarWidth -> {
                update { it.copy(sidebarWidthDp = event.widthDp) }
                sidebarLayoutRepository.saveWidth(event.widthDp)
            }

            is MainEvent.SetMiniRailCollapsed -> {
                update { it.copy(miniRailCollapsed = event.collapsed) }
                sidebarLayoutRepository.saveMiniRailCollapsed(event.collapsed)
            }

            is MainEvent.SelectChannel -> {
                update { it.copy(returnToBrowse = false) }
                selectChannel(event.login, event.scrollToMessageId)
            }

            MainEvent.ShowBrowse -> update { it.copy(showBrowse = true, sidebarExpanded = false) }
            MainEvent.ReturnToBrowse -> update {
                it.copy(
                    showBrowse = true,
                    returnToBrowse = false,
                    sidebarExpanded = false
                )
            }

            MainEvent.ReturnToStream -> update {
                it.copy(
                    showBrowse = false,
                    returnToBrowse = true
                )
            }

            MainEvent.HideBrowse -> update { it.copy(showBrowse = false) }
            is MainEvent.OpenRecentChannel -> openRecentChannel(
                event.login,
                event.displayName,
                event.avatarUrl,
                event.fromBrowse
            )

            is MainEvent.ForgetRecentChannel -> forgetRecentChannel(event.login)
            is MainEvent.KeepRecentChannel -> keepRecentChannel(event.login)
            is MainEvent.ToggleLiveNotify -> liveAlertsRepository.toggle(event.login)
            MainEvent.SelectMentionsChannel -> update {
                it.copy(
                    mentionsChannelActive = true,
                    sidebarExpanded = false,
                    showMentionsFeed = false
                )
            }

            MainEvent.CloseMentionsChannel -> update { it.copy(mentionsChannelActive = false) }
            MainEvent.ClearPendingScrollMessage -> update { it.copy(pendingScrollMessageId = null) }
            is MainEvent.OpenMonitorTab -> update {
                it.copy(
                    monitorTabs = (it.monitorTabs + event.login).distinct(),
                    activeChannelLogin = event.login,
                    mentionsChannelActive = false,
                    showMentionsFeed = false,
                    sidebarExpanded = false
                )
            }

            is MainEvent.CloseMonitorTab -> update {
                val remaining = it.monitorTabs - event.login
                val nextActive = if (it.activeChannelLogin == event.login)
                    (remaining.firstOrNull() ?: it.openChannels.firstOrNull()?.login)
                else it.activeChannelLogin
                it.copy(monitorTabs = remaining, activeChannelLogin = nextActive)
            }

            is MainEvent.CloseChannel -> {
                update { it.copy(returnToBrowse = false) }
                closeChannel(event.login)
            }

            is MainEvent.AddChannel -> addChannels(listOf(event))
            is MainEvent.AddChannels -> addChannels(event.channels)

            is MainEvent.MarkMentionRead -> {
                update { state ->
                    val alreadyRead =
                        state.mentions.find { it.messageId == event.messageId }?.isRead == true
                    if (!alreadyRead) {
                        state.copy(
                            mentions = state.mentions.map { m ->
                                if (m.messageId == event.messageId) m.copy(isRead = true) else m
                            },
                            unreadMentionsCount = (state.unreadMentionsCount - 1).coerceAtLeast(0)
                        )
                    } else state
                }
                viewModelScope.launch { mentionRepository.markAsRead(event.messageId) }
            }

            MainEvent.ShowAddChannelDialog -> {
                channelLookup.cancel()
                update {
                    it.copy(
                        isAddChannelDialogVisible = true,
                        addChannelQuery = "",
                        searchResults = emptyList(),
                        addChannelPreview = null,
                        isResolvingPreview = false
                    )
                }
            }

            MainEvent.HideAddChannelDialog -> {
                channelLookup.cancel()
                update { it.copy(isAddChannelDialogVisible = false, addChannelPreview = null, isResolvingPreview = false) }
            }
            is MainEvent.UpdateAddChannelQuery -> updateAddChannelQuery(event.query, state.value.addChannelPlatform)
            is MainEvent.SetAddChannelPlatform -> updateAddChannelQuery(state.value.addChannelQuery, event.platform)
            MainEvent.OpenTypedChannel -> openTypedChannel()
            MainEvent.SearchChannels -> searchChannels()
            is MainEvent.ShowCreateFolderDialog -> update {
                it.copy(
                    isCreateFolderDialogVisible = true,
                    newFolderName = "",
                    newFolderColor = FolderColors.DEFAULT_HEX,
                    newFolderSeedChannel = event.seedChannelLogin
                )
            }

            MainEvent.HideCreateFolderDialog -> update {
                it.copy(isCreateFolderDialogVisible = false, newFolderSeedChannel = null)
            }

            is MainEvent.UpdateNewFolderName -> update { it.copy(newFolderName = event.name) }
            is MainEvent.UpdateNewFolderColor -> update { it.copy(newFolderColor = event.colorHex) }
            MainEvent.CreateFolder -> createFolder()
            is MainEvent.ShowEditFolderDialog -> update { state ->
                val folder = state.folders.find { it.id == event.folderId }
                if (folder == null) state else state.copy(
                    editingFolderId = folder.id,
                    editFolderName = folder.name,
                    editFolderColor = FolderColors.normalize(folder.color)
                )
            }

            MainEvent.HideEditFolderDialog -> update { it.copy(editingFolderId = null) }
            is MainEvent.UpdateEditFolderName -> update { it.copy(editFolderName = event.name) }
            is MainEvent.UpdateEditFolderColor -> update { it.copy(editFolderColor = event.colorHex) }
            MainEvent.SaveFolderEdit -> saveFolderEdit()
            is MainEvent.ReorderChannels -> {
                update { state ->
                    val channels = state.openChannels.toMutableList()
                    if (event.fromIndex in channels.indices && event.toIndex in channels.indices) {
                        val item = channels.removeAt(event.fromIndex)
                        channels.add(event.toIndex, item)
                        state.copy(openChannels = channels)
                    } else state
                }
                saveChannelState()
            }

            is MainEvent.ReorderUnfolderedChannels -> {
                update { state ->
                    val list = state.unfolderedChannels.toMutableList()
                    if (event.fromIndex in list.indices && event.toIndex in list.indices) {
                        val item = list.removeAt(event.fromIndex)
                        list.add(event.toIndex, item)
                        state.copy(unfolderedChannels = list)
                    } else state
                }
                saveChannelState()
            }

            is MainEvent.ReorderFolderChannels -> {
                update { state ->
                    val folders = state.folders.map { folder ->
                        if (folder.id == event.folderId) {
                            val list = folder.channels.toMutableList()
                            if (event.fromIndex in list.indices && event.toIndex in list.indices) {
                                val item = list.removeAt(event.fromIndex)
                                list.add(event.toIndex, item)
                            }
                            folder.copy(channels = list)
                        } else folder
                    }
                    state.copy(folders = folders)
                }
                saveChannelState()
            }

            is MainEvent.DropChannelOnFolder -> moveChannelToFolder(
                event.channelLogin,
                event.folderId
            )

            is MainEvent.ToggleFolder -> toggleFolder(event.folderId)
            is MainEvent.DeleteFolder -> deleteFolder(event.folderId)
            is MainEvent.MoveChannelToFolder -> moveChannelToFolder(
                event.channelLogin,
                event.folderId
            )

            is MainEvent.SelectAccount -> selectAccount(event.account)
            MainEvent.AddAccount -> sendEffect(MainEffect.NavigateToAuth)
            is MainEvent.DeleteAccount -> deleteAccount(event.userId)
            MainEvent.ReconnectChat -> chatRepository.reconnect()
            MainEvent.ShowSettings -> update { it.copy(showSettings = true) }
            MainEvent.HideSettings -> update { it.copy(showSettings = false) }

            is MainEvent.IncrementMentionCount -> {
                incrementMentionCount(event.channelLogin)

                update { it.copy(unreadMentionsCount = it.unreadMentionsCount + 1) }
            }

            is MainEvent.ResetMentionCount -> resetMentionCount(event.channelLogin)
            MainEvent.NavigateToAuth -> {
                AppRestarter.restart(delayMs = 300L)
            }

            MainEvent.ToggleWhisperPanel -> {
                update {
                    it.copy(
                        showWhisperPanel = !it.showWhisperPanel,
                        showMentionsFeed = false
                    )
                }
                if (state.value.showWhisperPanel) whisperSync.refreshSoon(0L)
            }

            MainEvent.HideWhisperPanel -> update { it.copy(showWhisperPanel = false) }

            is MainEvent.OpenWhisperWith -> {

                if (event.userId.isEmpty()) {
                    update { it.copy(activeWhisperUserId = null, showWhisperPanel = false) }
                    return
                }

                update { state ->
                    val existing = state.whisperConversations.find { it.userId == event.userId }
                    val conversations = if (existing == null) {
                        state.whisperConversations + WhisperConversation(
                            userId = event.userId,
                            username = event.username,
                            displayName = event.displayName,
                            avatarUrl = event.avatarUrl,
                            color = event.color
                        )
                    } else {
                        state.whisperConversations.map {
                            if (it.userId == event.userId) it.copy(
                                unreadCount = 0,
                                avatarUrl = it.avatarUrl.ifBlank { event.avatarUrl }
                            ) else it
                        }
                    }
                    state.copy(
                        whisperConversations = conversations,
                        activeWhisperUserId = event.userId,
                        showWhisperPanel = true,
                        showMentionsFeed = false,
                        totalUnreadWhispers = conversations.sumOf { it.unreadCount }
                    )
                }
                whisperSync.open(event.userId)
            }

            is MainEvent.SendWhisper -> sendWhisperMessage(
                event.toUserId,
                event.toUsername,
                event.text
            )

            is MainEvent.ReceiveWhisper -> receiveWhisper(
                event.fromUserId,
                event.fromUsername,
                event.fromDisplayName,
                event.fromColor,
                event.text
            )

            is MainEvent.MarkWhisperRead -> {
                markWhisperRead(event.userId)
                whisperSync.open(event.userId)
            }

            MainEvent.ToggleMentionsFeed -> update {
                it.copy(
                    showMentionsFeed = !it.showMentionsFeed,
                    showWhisperPanel = false
                )
            }

            MainEvent.HideMentionsFeed -> update { it.copy(showMentionsFeed = false) }
            is MainEvent.MarkChannelMentionsRead -> markChannelMentionsRead(event.channelLogin)
            MainEvent.MarkAllMentionsRead -> {
                update {
                    it.copy(
                        mentions = it.mentions.map { m -> m.copy(isRead = true) },
                        unreadMentionsCount = 0
                    )
                }
                viewModelScope.launch { mentionRepository.markAllAsRead() }
            }

            is MainEvent.AddMentionEntry -> {
                val alreadyExists =
                    state.value.mentions.any { it.messageId == event.entry.messageId }
                if (!alreadyExists) {
                    val isMuted = mentionMuteRepository.isMuted(
                        userLogin = event.entry.fromUsername,
                        channelLogin = event.entry.channelLogin
                    )
                    update {
                        it.copy(
                            mentions = (listOf(event.entry) + it.mentions).take(200),
                            unreadMentionsCount = if (isMuted) it.unreadMentionsCount else it.unreadMentionsCount + 1
                        )
                    }
                    viewModelScope.launch { mentionRepository.saveMention(event.entry) }
                }
            }

            is MainEvent.MuteMentionsUser -> {
                mentionMuteRepository.muteUser(event.userLogin)
            }

            is MainEvent.UnmuteMentionsUser -> {
                mentionMuteRepository.unmuteUser(event.userLogin)
            }

            is MainEvent.MuteMentionsChannel -> {
                mentionMuteRepository.muteChannel(event.channelLogin)
                refreshChannelMuteFlags()
            }

            is MainEvent.UnmuteMentionsChannel -> {
                mentionMuteRepository.unmuteChannel(event.channelLogin)
                refreshChannelMuteFlags()
            }

            is MainEvent.MuteMentionsUserInChannel -> {
                mentionMuteRepository.muteUserInChannel(event.userLogin, event.channelLogin)
            }

            is MainEvent.UnmuteMentionsUserInChannel -> {
                mentionMuteRepository.unmuteUserInChannel(event.userLogin, event.channelLogin)
            }

            MainEvent.ShowChattersPanel -> update { it.copy(showChattersPanel = true) }
            MainEvent.HideChattersPanel -> update { it.copy(showChattersPanel = false) }
            is MainEvent.SetActiveChatChannelId -> update { state ->
                val login = state.activeChannelLogin?.lowercase() ?: ""
                val newMap = if (login.isNotEmpty() && event.channelId.isNotEmpty())
                    state.channelIdMap + (login to event.channelId)
                else state.channelIdMap
                state.copy(activeChatChannelId = event.channelId, channelIdMap = newMap)
            }
        }
    }

    private fun observeWhispers() {
        viewModelScope.launch {
            chatRepository.events.collect { event ->
                if (event is IrcEvent.Whisper) {
                    receiveWhisper(
                        fromUserId = event.userId,
                        fromUsername = event.fromUser,
                        fromDisplayName = event.displayName,
                        fromColor = event.color,
                        text = event.message
                    )
                }
            }
        }
    }

    private fun openWhisperWith(
        userId: String,
        username: String,
        displayName: String,
        avatarUrl: String,
        color: String?
    ) {
        update { state ->
            val existing = state.whisperConversations.find { it.userId == userId }
            val conversations = if (existing == null) {
                state.whisperConversations + WhisperConversation(
                    userId = userId, username = username, displayName = displayName,
                    avatarUrl = avatarUrl, color = color
                )
            } else {
                state.whisperConversations.map { if (it.userId == userId) it.copy(unreadCount = 0) else it }
            }
            state.copy(
                whisperConversations = conversations,
                activeWhisperUserId = userId,
                showWhisperPanel = true,
                totalUnreadWhispers = conversations.sumOf { it.unreadCount }
            )
        }
    }

    private fun sendWhisperMessage(toUserId: String, toUsername: String, text: String) {
        val account = state.value.selectedAccount ?: return
        val msg = WhisperMessage(
            fromUserId = account.userId,
            fromUsername = account.login,
            fromDisplayName = account.displayName,
            text = text,
            isOwn = true
        )
        update { state ->
            val conversations = state.whisperConversations.toMutableList()
            val idx = conversations.indexOfFirst { it.userId == toUserId }
            if (idx >= 0) {
                conversations[idx] =
                    conversations[idx].copy(messages = conversations[idx].messages + msg)
            } else {
                conversations.add(
                    WhisperConversation(
                        userId = toUserId,
                        username = toUsername,
                        displayName = toUsername,
                        messages = listOf(msg)
                    )
                )
            }
            state.copy(whisperConversations = conversations)
        }
        viewModelScope.launch {
            try {
                apiClient.sendWhisper(
                    accessToken = account.accessToken,
                    fromUserId = account.userId,
                    toUserId = toUserId,
                    message = text
                )
            } catch (e: Exception) {
                Napier.e("Whisper send failed: ${e.message}", tag = TAG)
                sendEffect(MainEffect.ShowError(uiText(Res.string.main_vm_failed_to_send_whisper)))
            }
        }
    }

    private fun receiveWhisper(
        fromUserId: String,
        fromUsername: String,
        fromDisplayName: String,
        fromColor: String?,
        text: String
    ) {
        val msg = WhisperMessage(
            fromUserId = fromUserId,
            fromUsername = fromUsername,
            fromDisplayName = fromDisplayName,
            fromColor = fromColor,
            text = text,
            isOwn = false
        )
        val isActiveConvo =
            state.value.activeWhisperUserId == fromUserId && state.value.showWhisperPanel
        update { state ->
            val conversations = state.whisperConversations.toMutableList()
            val idx = conversations.indexOfFirst { it.userId == fromUserId }
            if (idx >= 0) {
                val conv = conversations.removeAt(idx)
                conversations.add(
                    0, conv.copy(
                        messages = conv.messages + msg,
                        unreadCount = if (isActiveConvo) 0 else conv.unreadCount + 1
                    )
                )
            } else {
                conversations.add(
                    0, WhisperConversation(
                        userId = fromUserId, username = fromUsername, displayName = fromDisplayName,
                        color = fromColor, messages = listOf(msg),
                        unreadCount = if (isActiveConvo) 0 else 1
                    )
                )
            }
            state.copy(
                whisperConversations = conversations,
                totalUnreadWhispers = conversations.sumOf { it.unreadCount }
            )
        }
        if (!isActiveConvo) {
            viewModelScope.launch { sendEffect(MainEffect.IncomingWhisper(fromDisplayName, text)) }
        }
        whisperSync.onIncoming(fromUserId)
    }

    private fun markWhisperRead(userId: String) {
        update { state ->
            val conversations = state.whisperConversations.map {
                if (it.userId == userId) it.copy(unreadCount = 0) else it
            }
            state.copy(
                whisperConversations = conversations,
                totalUnreadWhispers = conversations.sumOf { it.unreadCount }
            )
        }
    }

    private fun loadAccounts() {
        viewModelScope.launch {
            getAccountsUseCase().collectLatest { accounts ->
                val previousId = state.value.selectedAccount?.userId
                val selected =
                    accounts.firstOrNull { it.userId == previousId } ?: accounts.firstOrNull()
                val needsReauth = selected != null && !selected.scopes.contains("user:write:chat")
                update { state ->
                    state.copy(
                        accounts = accounts,
                        selectedAccount = selected,
                        isGuest = accounts.isEmpty(),
                        needsReauth = needsReauth
                    )
                }
                val account = state.value.selectedAccount
                if (account != null) connectToChat(account) else connectAnonymous()
            }
        }
    }

    private fun connectToChat(account: TwitchAccount) {
        viewModelScope.launch {
            try {
                connectChatUseCase(account)
                launch { emoteRepository.loadGlobalEmotes() }
                launch { thirdPartyBadgeRepository.loadAll() }
                launch { sevenTvEventApi.connect() }
                launch {
                    try {
                        val res =
                            apiClient.getModeratedChannels(account.accessToken, account.userId)
                        if (res is Result.Success) {
                            update { it.copy(moderatedChannelIds = res.data) }
                        }
                    } catch (_: Exception) {
                    }
                }
                launch { checkTokenScopes(account) }
                Napier.d("Connected as ${account.login}", tag = TAG)
            } catch (e: Exception) {
                Napier.e("Failed to connect: ${e.message}", e, tag = TAG)
                sendEffect(
                    MainEffect.ShowError(
                        uiText(
                            Res.string.main_vm_failed_to_connect,
                            e.message
                        )
                    )
                )
            }
        }
    }

    private suspend fun checkTokenScopes(account: TwitchAccount) {
        try {
            val r = apiClient.validateToken(account.accessToken)
            if (r !is Result.Success) return
            val granted = r.data.scopes.toSet()
            val missing = AppConfig.REQUIRED_SCOPES.filter { it !in granted }
            if (missing.isNotEmpty()) {
                Napier.w("Token missing ${missing.size} scopes: $missing", tag = TAG)
                val fingerprint = missing.sorted().joinToString(",")
                if (settings.getStringOrNull(KEY_WARNED_SCOPES) != fingerprint) {
                    settings.putString(KEY_WARNED_SCOPES, fingerprint)
                    sendEffect(
                        MainEffect.ShowError(
                            uiText(
                                Res.string.token_stale_warning,
                                missing.size
                            )
                        )
                    )
                }
            } else {
                settings.remove(KEY_WARNED_SCOPES)
            }
        } catch (e: Exception) {
            Napier.w("Scope check failed: ${e.message}", tag = TAG)
        }
    }

    private fun connectAnonymous() {
        viewModelScope.launch {
            try {
                chatRepository.connectAnonymous()
                launch { emoteRepository.loadGlobalEmotes() }
                launch { thirdPartyBadgeRepository.loadAll() }
                Napier.d("Connected anonymously", tag = TAG)
            } catch (e: Exception) {
                Napier.e("Failed to connect anonymously: ${e.message}", e, tag = TAG)
            }
        }
    }

    private fun restoreSidebarLayout() {
        val layout = sidebarLayoutRepository.load()
        update {
            it.copy(
                sidebarCollapsed = layout.collapsed,
                sidebarWidthDp = layout.widthDp,
                miniRailCollapsed = layout.miniRailCollapsed
            )
        }
    }

    private fun markChannelMentionsRead(channelLogin: String) {
        val login = channelLogin.lowercase()
        val toMark = state.value.mentions.filter {
            !it.isRead && it.channelLogin.equals(login, ignoreCase = true)
        }
        if (toMark.isEmpty()) return
        update { state ->
            state.copy(
                mentions = state.mentions.map { m ->
                    if (!m.isRead && m.channelLogin.equals(
                            login,
                            ignoreCase = true
                        )
                    ) m.copy(isRead = true) else m
                },
                unreadMentionsCount = (state.unreadMentionsCount - toMark.size).coerceAtLeast(0)
            )
        }
        viewModelScope.launch {
            toMark.forEach { mentionRepository.markAsRead(it.messageId) }
        }
    }

    private fun selectChannel(login: String, scrollToMessageId: String? = null) {
        if (login.startsWith("/")) {
            update {
                it.copy(
                    monitorTabs = (it.monitorTabs + login).distinct(),
                    activeChannelLogin = login,
                    mentionsChannelActive = false,
                    showMentionsFeed = false,
                    sidebarExpanded = false
                )
            }
            return
        }
        val normalized = login.lowercase().removePrefix("#")
        dismissSystemNotifications(normalized)
        val existing = state.value.openChannels.find { it.login == normalized }
        if (existing == null) {
            val recent = state.value.recentChannels.find { it.login == normalized }
            if (recent != null) openRecentChannel(
                recent.login,
                recent.displayName,
                recent.profileImageUrl
            )
            else addChannels(listOf(MainEvent.AddChannel(normalized)))
            return
        }
        update { state ->
            val restoredChannelId = state.channelIdMap[normalized] ?: ""
            state.copy(
                activeChannelLogin = normalized,
                activeChatChannelId = restoredChannelId,
                sidebarExpanded = false,
                showMentionsFeed = false,
                mentionsChannelActive = false,
                pendingScrollMessageId = scrollToMessageId,
                openChannels = state.openChannels.map {
                    if (it.login == normalized) it.copy(unreadCount = 0) else it
                },
                unfolderedChannels = state.unfolderedChannels.map {
                    if (it.login == normalized) it.copy(unreadCount = 0) else it
                },
                folders = state.folders.map { folder ->
                    folder.copy(channels = folder.channels.map {
                        if (it.login == normalized) it.copy(unreadCount = 0) else it
                    })
                }
            )
        }
        markChannelMentionsRead(normalized)
        saveChannelState()
    }

    private fun addChannels(requests: List<MainEvent.AddChannel>) {
        val open = state.value.openChannels.mapTo(HashSet()) { it.login }
        val normalized = requests
            .map { it.copy(login = it.login.lowercase().removePrefix("#").trim()) }
            .filter { it.login.isNotEmpty() }
            .distinctBy { it.login }
        val focus = normalized.firstOrNull()?.login ?: return
        val tabs = normalized.filterNot { it.login in open }.map { request ->
            ChannelTab(
                login = request.login,
                displayName = request.displayName.ifEmpty { defaultDisplayName(request.login) },
                profileImageUrl = request.profileImageUrl,
                notificationsMuted = mentionMuteRepository.isChannelMuted(request.login)
            )
        }
        update { state ->
            state.copy(
                openChannels = state.openChannels + tabs,
                activeChannelLogin = focus,
                isAddChannelDialogVisible = false,
                sidebarExpanded = false,
                unfolderedChannels = state.unfolderedChannels + tabs
            )
        }
        if (tabs.isEmpty()) return
        saveChannelState()
        viewModelScope.launch {
            tabs.forEach { tab ->
                try {
                    joinChannelUseCase(tab.login)
                    Napier.d("Joined channel: ${tab.login}", tag = TAG)
                } catch (e: Exception) {
                    Napier.e("Failed to join ${tab.login}: ${e.message}", e, tag = TAG)
                    sendEffect(
                        MainEffect.ShowError(
                            uiText(
                                Res.string.main_vm_failed_to_join,
                                tab.login
                            )
                        )
                    )
                }
            }
            pollLiveStatus()
        }
    }

    private fun closeChannel(login: String) {
        if (state.value.openChannels.none { it.login == login } &&
            state.value.recentChannels.any { it.login == login }
        ) {
            forgetRecentChannel(login)
            return
        }
        update { state ->
            val newOpen = state.openChannels.filter { it.login != login }
            val newActive =
                if (state.activeChannelLogin == login) newOpen.lastOrNull()?.login else state.activeChannelLogin
            state.copy(
                openChannels = newOpen,
                activeChannelLogin = newActive,
                unfolderedChannels = state.unfolderedChannels.filter { it.login != login }
            )
        }
        saveChannelState()
        viewModelScope.launch {
            try {
                chatRepository.partChannel(login)
            } catch (e: Exception) {
                Napier.w("Failed to part $login: ${e.message}", tag = TAG)
            }
        }
    }

    private fun RecentChannel.toTab(previous: ChannelTab?): ChannelTab = ChannelTab(
        login = login,
        displayName = previous?.displayName?.takeUnless { it.equals(login, ignoreCase = true) }
            ?: displayName,
        profileImageUrl = previous?.profileImageUrl?.ifEmpty { null } ?: avatarUrl,
        isLive = previous?.isLive == true,
        notificationsMuted = mentionMuteRepository.isChannelMuted(login)
    )

    private fun List<RecentChannel>.toTabs(current: List<ChannelTab>): List<ChannelTab> =
        map { recent -> recent.toTab(current.firstOrNull { it.login == recent.login }) }

    private fun restoreRecentChannels() {
        val recents = recentChannelsRepository.load()
        if (recents.isNotEmpty()) update { it.copy(recentChannels = recents.toTabs(emptyList())) }
    }

    private fun restoreActiveRecentChannel() {
        val active = settings.getStringOrNull(KEY_ACTIVE_CHANNEL) ?: return
        val current = state.value
        if (current.openChannels.any { it.login == active }) return
        if (current.recentChannels.none { it.login == active }) return
        update { it.copy(activeChannelLogin = active) }
        viewModelScope.launch {
            try {
                joinChannelUseCase(active)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Napier.w("Failed to restore recent channel $active: ${e.message}", tag = TAG)
            }
        }
    }

    private fun openRecentChannel(
        login: String,
        displayName: String,
        avatarUrl: String,
        fromBrowse: Boolean = false
    ) {
        val normalized = login.lowercase().removePrefix("#").trim()
        if (normalized.isEmpty()) return
        if (state.value.openChannels.any { it.login == normalized }) {
            update { it.copy(showBrowse = false, returnToBrowse = fromBrowse) }
            selectChannel(normalized)
            return
        }
        val previous = state.value.recentChannels
        val recents = recentChannelsRepository.remember(normalized, displayName, avatarUrl)
        if (recents.none { it.login == normalized }) return
        dismissSystemNotifications(normalized)
        update { state ->
            state.copy(
                recentChannels = recents.toTabs(state.recentChannels),
                activeChannelLogin = normalized,
                activeChatChannelId = state.channelIdMap[normalized] ?: "",
                sidebarExpanded = false,
                showBrowse = false,
                returnToBrowse = fromBrowse,
                showMentionsFeed = false,
                mentionsChannelActive = false
            )
        }
        saveChannelState()
        partEvictedRecents(previous, recents)
        viewModelScope.launch {
            try {
                joinChannelUseCase(normalized)
                pollLiveStatus()
            } catch (e: Exception) {
                Napier.e("Failed to join recent $normalized: ${e.message}", e, tag = TAG)
                sendEffect(
                    MainEffect.ShowError(
                        uiText(
                            Res.string.main_vm_failed_to_join,
                            normalized
                        )
                    )
                )
            }
        }
    }

    private fun partEvictedRecents(previous: List<ChannelTab>, current: List<RecentChannel>) {
        val kept = current.map { it.login }.toSet()
        val state = state.value
        previous.map { it.login }
            .filter { it !in kept && it != state.activeChannelLogin && state.openChannels.none { open -> open.login == it } }
            .forEach { login ->
                viewModelScope.launch {
                    runCatching {
                        chatRepository.partChannel(
                            login
                        )
                    }
                }
            }
    }

    private fun forgetRecentChannel(login: String) {
        val recents = recentChannelsRepository.forget(login)
        val isOpen = state.value.openChannels.any { it.login == login }
        update { state ->
            val nextActive = if (state.activeChannelLogin == login && !isOpen) {
                state.openChannels.lastOrNull()?.login
            } else {
                state.activeChannelLogin
            }
            state.copy(
                recentChannels = recents.toTabs(state.recentChannels),
                activeChannelLogin = nextActive
            )
        }
        saveChannelState()
        if (!isOpen) viewModelScope.launch { runCatching { chatRepository.partChannel(login) } }
    }

    private fun promoteRecentChannel(login: String): Boolean {
        val tab = state.value.recentChannels.find { it.login == login } ?: return false
        if (state.value.openChannels.any { it.login == login }) return false
        val recents = recentChannelsRepository.forget(login)
        update { state ->
            state.copy(
                recentChannels = recents.toTabs(state.recentChannels),
                openChannels = state.openChannels + tab,
                unfolderedChannels = state.unfolderedChannels + tab
            )
        }
        saveChannelState()
        return true
    }

    private fun keepRecentChannel(login: String) {
        if (promoteRecentChannel(login)) selectChannel(login)
    }

    private fun updateAddChannelQuery(query: String, selected: PlatformId) {
        val platform = channelLookup.platformFor(query, selected)
        update {
            it.copy(
                addChannelQuery = query,
                addChannelPlatform = platform,
                searchResults = if (platform == PlatformId.Twitch) it.searchResults else emptyList()
            )
        }
        channelLookup.lookup(query, platform)
    }

    private fun openTypedChannel() {
        val s = state.value
        val channel = channelLookup.resolve(s.addChannelQuery, s.addChannelPlatform)
        if (channel == null) {
            sendEffect(MainEffect.ShowError(uiText(Res.string.main_vm_channel_not_recognized)))
            return
        }
        val preview = s.addChannelPreview?.takeIf { it.channel.platform == channel.platform }
        val key = preview?.channel?.key ?: channel.key
        addChannels(listOf(MainEvent.AddChannel(key, preview?.avatarUrl.orEmpty(), preview?.displayName.orEmpty())))
    }

    private fun searchChannels() {
        val account = state.value.selectedAccount
        val query = state.value.addChannelQuery.trim()
        if (query.isBlank()) return
        if (state.value.addChannelPlatform != PlatformId.Twitch) return
        if (account == null) {
            addChannels(listOf(MainEvent.AddChannel(query))); return
        }
        viewModelScope.launch {
            update { it.copy(isSearching = true) }
            when (val result = searchChannelsUseCase(query, account.accessToken)) {
                is Result.Success -> update {
                    it.copy(
                        searchResults = result.data.distinctBy { it.login },
                        isSearching = false
                    )
                }

                is Result.Error -> {
                    update { it.copy(isSearching = false) }; sendEffect(
                        MainEffect.ShowError(
                            uiText(
                                Res.string.main_vm_search_failed
                            )
                        )
                    )
                }

                is Result.Loading -> {}
            }
        }
    }

    private fun restoreFolders() {
        try {
            val folders = channelFolderRepository.getAllFolders()
            if (folders.isNotEmpty()) {
                val foldersWithChannels = folders.map { folder ->
                    val channelLogins = channelFolderRepository.getChannelLoginsInFolder(folder.id)
                    val channelTabs = channelLogins.map { login ->
                        ChannelTab(
                            login = login,
                            displayName = defaultDisplayName(login),
                            notificationsMuted = mentionMuteRepository.isChannelMuted(login)
                        )
                    }
                    folder.copy(channels = channelTabs)
                }
                val folderedLogins =
                    foldersWithChannels.flatMap { it.channels }.map { it.login }.toSet()
                update { state ->
                    state.copy(
                        folders = foldersWithChannels,
                        unfolderedChannels = state.unfolderedChannels.filter { it.login !in folderedLogins }
                    )
                }
            }
        } catch (e: Exception) {
            Napier.w("Failed to restore folders: ${e.message}", tag = TAG)
        }
    }

    private fun createFolder() {
        val name = state.value.newFolderName.trim()
        if (name.isEmpty()) return
        val seedChannel = state.value.newFolderSeedChannel
        val folder = ChannelFolder(
            id = "folder_${Clock.System.now().toEpochMilliseconds()}",
            name = name,
            color = state.value.newFolderColor,
            isExpanded = true
        )
        update { state ->
            state.copy(
                folders = state.folders + folder,
                isCreateFolderDialogVisible = false,
                newFolderName = "",
                newFolderColor = FolderColors.DEFAULT_HEX,
                newFolderSeedChannel = null
            )
        }
        try {
            channelFolderRepository.insertFolder(folder, sortOrder = state.value.folders.size)
        } catch (e: Exception) {
            Napier.w("Failed to persist folder: ${e.message}", tag = TAG)
            return
        }
        seedChannel?.let { moveChannelToFolder(it, folder.id) }
    }

    private fun saveFolderEdit() {
        val folderId = state.value.editingFolderId ?: return
        val name = state.value.editFolderName.trim()
        if (name.isEmpty()) return
        val color = state.value.editFolderColor
        update { state ->
            state.copy(
                folders = state.folders.map {
                    if (it.id == folderId) it.copy(name = name, color = color) else it
                },
                editingFolderId = null
            )
        }
        try {
            channelFolderRepository.updateFolderName(folderId, name)
            channelFolderRepository.updateFolderColor(folderId, color)
        } catch (e: Exception) {
            Napier.w("Failed to persist folder edit: ${e.message}", tag = TAG)
        }
    }

    private fun toggleFolder(folderId: String) {
        update { state ->
            state.copy(folders = state.folders.map {
                if (it.id == folderId) it.copy(isExpanded = !it.isExpanded) else it
            })
        }
        val expanded = state.value.folders.find { it.id == folderId }?.isExpanded ?: return
        try {
            channelFolderRepository.updateFolderExpanded(folderId, expanded)
        } catch (e: Exception) {
            Napier.w("Failed to persist folder toggle: ${e.message}", tag = TAG)
        }
    }

    private fun deleteFolder(folderId: String) {
        update { state ->
            val folder = state.folders.find { it.id == folderId }
            val channelsToMove = folder?.channels ?: emptyList()
            state.copy(
                folders = state.folders.filter { it.id != folderId },
                unfolderedChannels = state.unfolderedChannels + channelsToMove
            )
        }
        try {
            channelFolderRepository.deleteFolder(folderId)
        } catch (e: Exception) {
            Napier.w("Failed to delete folder from DB: ${e.message}", tag = TAG)
        }
    }

    private fun moveChannelToFolder(channelLogin: String, folderId: String?) {
        promoteRecentChannel(channelLogin)
        val currentFolderId =
            state.value.folders.find { folder -> folder.channels.any { it.login == channelLogin } }?.id
        update { state ->
            val channel = state.openChannels.find { it.login == channelLogin }
                ?: state.unfolderedChannels.find { it.login == channelLogin }
                ?: state.folders.flatMap { it.channels }.find { it.login == channelLogin }
                ?: return@update state
            if (folderId == null) {
                val updatedFolders =
                    state.folders.map { folder -> folder.copy(channels = folder.channels.filter { it.login != channelLogin }) }
                state.copy(
                    folders = updatedFolders,
                    unfolderedChannels = if (state.unfolderedChannels.none { it.login == channelLogin }) state.unfolderedChannels + channel else state.unfolderedChannels
                )
            } else {
                val updatedFolders = state.folders.map { folder ->
                    if (folder.id == folderId) {
                        if (folder.channels.none { it.login == channelLogin }) folder.copy(channels = folder.channels + channel) else folder
                    } else {
                        folder.copy(channels = folder.channels.filter { it.login != channelLogin })
                    }
                }
                state.copy(
                    folders = updatedFolders,
                    unfolderedChannels = state.unfolderedChannels.filter { it.login != channelLogin }
                )
            }
        }
        try {
            if (currentFolderId != null) channelFolderRepository.removeChannelFromFolder(
                channelLogin,
                currentFolderId
            )
            if (folderId != null) channelFolderRepository.addChannelToFolder(channelLogin, folderId)
        } catch (e: Exception) {
            Napier.w("Failed to persist channel-folder mapping: ${e.message}", tag = TAG)
        }
    }

    private fun incrementMentionCount(channelLogin: String) {
        if (channelLogin == state.value.activeChannelLogin) return
        update { state ->
            state.copy(
                openChannels = state.openChannels.map {
                    if (it.login == channelLogin) it.copy(unreadCount = it.unreadCount + 1) else it
                },
                unfolderedChannels = state.unfolderedChannels.map {
                    if (it.login == channelLogin) it.copy(unreadCount = it.unreadCount + 1) else it
                },
                folders = state.folders.map { folder ->
                    folder.copy(channels = folder.channels.map {
                        if (it.login == channelLogin) it.copy(unreadCount = it.unreadCount + 1) else it
                    })
                }
            )
        }
    }

    private fun resetMentionCount(channelLogin: String) {
        update { state ->
            state.copy(
                openChannels = state.openChannels.map {
                    if (it.login == channelLogin) it.copy(unreadCount = 0) else it
                },
                unfolderedChannels = state.unfolderedChannels.map {
                    if (it.login == channelLogin) it.copy(unreadCount = 0) else it
                },
                folders = state.folders.map { folder ->
                    folder.copy(channels = folder.channels.map {
                        if (it.login == channelLogin) it.copy(unreadCount = 0) else it
                    })
                }
            )
        }
    }

    private fun selectAccount(account: TwitchAccount) {
        update { it.copy(selectedAccount = account, isGuest = false) }; connectToChat(account)
    }

    private fun deleteAccount(userId: String) {
        viewModelScope.launch {
            try {
                deleteAccountUseCase(userId)

                val remaining = state.value.accounts.filter { it.userId != userId }
                if (remaining.isEmpty()) {
                    update {
                        it.copy(
                            selectedAccount = null,
                            isGuest = true,
                            needsReauth = false,
                            openChannels = emptyList(),
                            activeChannelLogin = ""
                        )
                    }
                    sendEffect(MainEffect.NavigateToAuth)
                }
            } catch (e: Exception) {
                sendEffect(MainEffect.ShowError(uiText(Res.string.main_vm_failed_to_delete_account)))
            }
        }
    }

    private fun restoreSavedChannels() {
        val saved = settings.getStringOrNull(KEY_OPEN_CHANNELS) ?: return
        val activeChannel = settings.getStringOrNull(KEY_ACTIVE_CHANNEL)
        val channelLogins = saved.split(",").filter { it.isNotBlank() }
        if (channelLogins.isEmpty()) return
        val openTabs = channelLogins.map { login ->
            ChannelTab(
                login = login,
                displayName = defaultDisplayName(login),
                notificationsMuted = mentionMuteRepository.isChannelMuted(login)
            )
        }
        val openSet = channelLogins.toSet()

        val savedUnfoldered = settings.getStringOrNull(KEY_UNFOLDERED_ORDER)
        val unfolderedTabs = if (savedUnfoldered != null) {
            val orderedLogins =
                savedUnfoldered.split(",").filter { it.isNotBlank() && it in openSet }
            val missing = channelLogins.filter { it !in orderedLogins.toSet() }
            (orderedLogins + missing).map { login ->
                ChannelTab(
                    login = login,
                    displayName = defaultDisplayName(login)
                )
            }
        } else {
            openTabs
        }

        update { state ->
            state.copy(
                openChannels = openTabs,
                unfolderedChannels = unfolderedTabs,
                activeChannelLogin = activeChannel ?: openTabs.firstOrNull()?.login
            )
        }
        viewModelScope.launch {
            channelLogins.forEach { login ->
                try {
                    joinChannelUseCase(login)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Napier.w("Failed to restore channel $login: ${e.message}", tag = TAG)
                }
            }
            chatRepository.connectionState.first { it is TwitchIrcClient.ConnectionState.Connected }
            fetchAndUpdateProfileImages()
            delay(1500)
            scanAllChannelsForMentions(channelLogins)
        }
    }

    private fun saveChannelState() {
        val channels = state.value.openChannels.joinToString(",") { it.login }
        settings.putString(KEY_OPEN_CHANNELS, channels)
        state.value.activeChannelLogin?.let { settings.putString(KEY_ACTIVE_CHANNEL, it) }
            ?: settings.remove(KEY_ACTIVE_CHANNEL)
        val unfolderedOrder = state.value.unfolderedChannels.joinToString(",") { it.login }
        settings.putString(KEY_UNFOLDERED_ORDER, unfolderedOrder)
    }

    private fun startLiveStatusPolling() {
        viewModelScope.launch {
            while (true) {
                delay(LIVE_POLL_INTERVAL_MS); pollLiveStatus()
            }
        }
        viewModelScope.launch { delay(3000); pollLiveStatus() }
    }

    private suspend fun pollLiveStatus() {
        val allLogins = getAllChannelLogins()
        if (allLogins.isEmpty()) return
        val twitchLogins = allLogins.filter(ChannelRef::isTwitchKey)
        val twitchLive = if (twitchLogins.isEmpty()) emptySet() else {
            val account = state.value.selectedAccount
            val helixLive = account?.let { helixLiveLogins(it.accessToken, twitchLogins) }
            helixLive ?: liveStatusClient.liveStreams(twitchLogins)?.keys ?: return
        }
        val platformProfiles = platformChannels.profiles(allLogins)
        rememberPlatformProfiles(platformProfiles)
        updateLiveStatus(twitchLive + platformProfiles.filterValues { it.live != null }.keys)
        fetchAndUpdateProfileImages()
    }

    private fun rememberPlatformProfiles(profiles: Map<String, ChannelProfile>) {
        profiles.forEach { (key, profile) ->
            knownProfiles[key] = ChannelSnapshot(login = key, channelId = profile.platformUserId, displayName = profile.displayName, avatarUrl = profile.avatarUrl)
        }
    }

    private suspend fun helixLiveLogins(accessToken: String, logins: List<String>): Set<String>? = try {
        val live = HashSet<String>()
        var complete = true
        for (batch in logins.chunked(HELIX_STREAMS_BATCH)) {
            val result = apiClient.getStreams(accessToken = accessToken, userLogins = batch, first = HELIX_STREAMS_BATCH)
            if (result !is Result.Success) {
                complete = false
                break
            }
            liveStreamsBoard.publish(batch, result.data.data)
            result.data.data.mapTo(live) { it.userLogin.lowercase() }
        }
        live.takeIf { complete }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.e("PollLive exception: ${e.message}", e, tag = TAG)
        null
    }

    private fun getAllChannelLogins(): List<String> {
        val s = state.value
        val logins = mutableSetOf<String>()
        s.openChannels.forEach { logins.add(it.login.lowercase()) }
        s.unfolderedChannels.forEach { logins.add(it.login.lowercase()) }
        s.folders.forEach { folder -> folder.channels.forEach { logins.add(it.login.lowercase()) } }
        s.recentChannels.forEach { logins.add(it.login.lowercase()) }
        return logins.toList()
    }

    private fun observeLiveAlertChannels() {
        viewModelScope.launch {
            liveAlertsRepository.channels.collect { channels ->
                update { it.copy(liveNotifyChannels = channels) }
            }
        }
    }

    private fun updateLiveStatus(liveLogins: Set<String>) {
        update { state ->
            state.copy(
                openChannels = state.openChannels.map { ch -> ch.copy(isLive = ch.login.lowercase() in liveLogins) },
                unfolderedChannels = state.unfolderedChannels.map { ch -> ch.copy(isLive = ch.login.lowercase() in liveLogins) },
                folders = state.folders.map { folder ->
                    folder.copy(channels = folder.channels.map { ch -> ch.copy(isLive = ch.login.lowercase() in liveLogins) })
                },
                recentChannels = state.recentChannels.map { ch -> ch.copy(isLive = ch.login.lowercase() in liveLogins) }
            )
        }
    }

    private val knownProfiles = HashMap<String, ChannelSnapshot?>()

    private fun ChannelTab.withKnownProfile(): ChannelTab {
        val profile = knownProfiles[login.lowercase()] ?: return this
        val name = profile.displayName.takeIf { it.isNotBlank() }
        val placeholder = displayName.equals(login, ignoreCase = true) || displayName.equals(defaultDisplayName(login), ignoreCase = true)
        return copy(
            profileImageUrl = profileImageUrl.ifEmpty { profile.avatarUrl },
            displayName = if (name != null && placeholder) name else displayName
        )
    }

    private fun defaultDisplayName(key: String): String =
        if (ChannelRef.isTwitchKey(key)) key else ChannelRef.fromKey(key)?.slug ?: key

    private suspend fun fetchAndUpdateProfileImages() {
        val missing = channelsMissingProfile()
        if (missing.isEmpty()) return
        val unknown = missing.filterNot(knownProfiles::containsKey).take(100)
        val (twitchUnknown, platformUnknown) = unknown.partition(ChannelRef::isTwitchKey)
        if (platformUnknown.isNotEmpty()) rememberPlatformProfiles(platformChannels.profiles(platformUnknown))
        if (twitchUnknown.isNotEmpty()) {
            val profiles = loadProfiles(twitchUnknown) ?: return
            twitchUnknown.forEach { knownProfiles[it] = profiles[it] }
        }
        fun enrich(ch: ChannelTab): ChannelTab = ch.withKnownProfile()
        update { state ->
            state.copy(
                openChannels = state.openChannels.map(::enrich),
                unfolderedChannels = state.unfolderedChannels.map(::enrich),
                folders = state.folders.map { folder -> folder.copy(channels = folder.channels.map(::enrich)) },
                recentChannels = state.recentChannels.map(::enrich)
            )
        }
    }

    private fun channelsMissingProfile(): List<String> {
        val s = state.value
        val tabs = (s.openChannels + s.unfolderedChannels + s.folders.flatMap { it.channels } + s.recentChannels)
            .groupBy { it.login.lowercase() }
        return getAllChannelLogins().filter { login ->
            val group = tabs[login]
            when {
                group == null -> login !in knownProfiles
                login in knownProfiles -> group.any { it.withKnownProfile() != it }
                else -> group.any { it.profileImageUrl.isEmpty() || it.displayName.equals(it.login, ignoreCase = true) }
            }
        }
    }

    private suspend fun loadProfiles(logins: List<String>): Map<String, ChannelSnapshot>? {
        val account = state.value.selectedAccount ?: return liveStatusClient.profiles(logins)
        return try {
            when (val result = apiClient.getUsers(accessToken = account.accessToken, logins = logins)) {
                is Result.Success -> result.data.data.associate { user ->
                    user.login.lowercase() to ChannelSnapshot(
                        login = user.login.lowercase(),
                        displayName = user.displayName,
                        avatarUrl = user.profileImageUrl
                    )
                }

                else -> liveStatusClient.profiles(logins)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.w("Failed to fetch profile images: ${e.message}", tag = TAG)
            null
        }
    }

    private fun formatWhisperTime(timestamp: Long): String {
        val instant = Instant.fromEpochMilliseconds(timestamp)
        val dt = instant.toLocalDateTime(TimeZone.currentSystemDefault())
        return "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
    }

    private fun formatMentionTime(ts: Long): String {
        val dt = Instant.fromEpochMilliseconds(ts).toLocalDateTime(TimeZone.currentSystemDefault())
        return "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
    }

    private fun parseHexColor(hex: String?): Color? {
        if (hex == null || !hex.startsWith("#")) return null
        return try {
            val v = hex.substring(1).toLong(16)
            Color(
                red = ((v shr 16) and 0xFF) / 255f,
                green = ((v shr 8) and 0xFF) / 255f,
                blue = (v and 0xFF) / 255f
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun loadPersistedMentions() {
        viewModelScope.launch {
            mentionRepository.pruneOld()
            val persisted = mentionRepository.loadMentions()
            if (persisted.isNotEmpty()) {
                update { st ->
                    val existingIds = st.mentions.mapTo(HashSet()) { it.messageId }
                    val merged = (st.mentions + persisted.filter { it.messageId !in existingIds })
                        .sortedByDescending { it.timestamp }
                        .take(200)
                    st.copy(
                        mentions = merged,
                        unreadMentionsCount = merged.count { !it.isRead }
                    )
                }
            }
        }
    }

    private fun observeLiveMentions() {
        viewModelScope.launch {
            merge(chatRepository.messages, platformTabs.messages).collect { message ->
                val account = state.value.selectedAccount ?: return@collect
                val platform = message.platform
                val self = if (platform == PlatformId.Twitch) {
                    MentionSelf(account.userId, account.login, account.displayName)
                } else {
                    platformAccounts.activeAccount(platform)?.let { MentionSelf(it.ref.key, it.login, it.displayName) } ?: return@collect
                }
                if (message.userId == self.userId) return@collect

                val settings = settingsSnapshot.current()
                val matched = checkMention(message, self.login, self.displayName, settings.highlightRules)
                if (!matched) return@collect

                val channelLogin = message.channelName.lowercase()
                val activeChannel = state.value.activeChannelLogin?.lowercase()
                val isActiveChannel = channelLogin == activeChannel

                val entry = MentionEntry(
                    messageId = message.id,
                    channelLogin = channelLogin,
                    fromUsername = message.username,
                    fromDisplayName = message.displayName,
                    fromColor = message.color,
                    text = message.message,
                    timestamp = message.timestamp,
                    isRead = isActiveChannel
                )

                if (state.value.mentions.any { it.messageId == entry.messageId }) return@collect

                val isMuted = mentionMuteRepository.isMuted(
                    userLogin = entry.fromUsername,
                    channelLogin = entry.channelLogin
                )

                update { st ->
                    st.copy(
                        mentions = (listOf(entry) + st.mentions).take(200),
                        unreadMentionsCount = if (isMuted || isActiveChannel) st.unreadMentionsCount else st.unreadMentionsCount + 1,

                        openChannels = if (isActiveChannel) st.openChannels else st.openChannels.map {
                            if (it.login == channelLogin) it.copy(unreadCount = it.unreadCount + 1) else it
                        },
                        unfolderedChannels = if (isActiveChannel) st.unfolderedChannels else st.unfolderedChannels.map {
                            if (it.login == channelLogin) it.copy(unreadCount = it.unreadCount + 1) else it
                        },
                        folders = if (isActiveChannel) st.folders else st.folders.map { folder ->
                            folder.copy(channels = folder.channels.map {
                                if (it.login == channelLogin) it.copy(unreadCount = it.unreadCount + 1) else it
                            })
                        }
                    )
                }

                viewModelScope.launch { mentionRepository.saveMention(entry) }

                if (!isMuted) {
                    sendEffect(
                        MainEffect.MentionToast(
                            channelLogin = channelLogin,
                            fromDisplayName = message.displayName,
                            text = message.message.take(100),
                            messageId = message.id
                        )
                    )
                }
            }
        }
    }

    private fun scanAllChannelsForMentions(channelLogins: List<String>) {
        val account = state.value.selectedAccount ?: return
        val activeChannel = state.value.activeChannelLogin?.lowercase()
        val settings = settingsSnapshot.current()
        val userId = account.userId

        channelLogins.forEach { login ->
            val normalized = login.lowercase()
            if (normalized == activeChannel || !ChannelRef.isTwitchKey(normalized)) return@forEach

            viewModelScope.launch {
                try {
                    val result = recentMessagesClient.getRecentMessages(normalized, limit = 100)
                    val messages = (result as? RecentMessagesResult.Success)
                        ?.messages ?: return@launch
                    messages.forEach { msg ->
                        if (msg.userId == userId) return@forEach

                        if (state.value.mentions.any { it.messageId == msg.id }) return@forEach

                        if (checkMention(msg, account.login, account.displayName, settings.highlightRules)) {
                            val entry = MentionEntry(
                                messageId = msg.id,
                                channelLogin = normalized,
                                fromUsername = msg.username,
                                fromDisplayName = msg.displayName,
                                fromColor = msg.color,
                                text = msg.message,
                                timestamp = msg.timestamp,
                                isRead = false
                            )
                            update { st ->
                                st.copy(
                                    mentions = (st.mentions + entry)
                                        .sortedByDescending { it.timestamp }
                                        .take(200),
                                    unreadMentionsCount = st.unreadMentionsCount + 1,
                                    openChannels = st.openChannels.map {
                                        if (it.login == normalized) it.copy(unreadCount = it.unreadCount + 1) else it
                                    },
                                    unfolderedChannels = st.unfolderedChannels.map {
                                        if (it.login == normalized) it.copy(unreadCount = it.unreadCount + 1) else it
                                    },
                                    folders = st.folders.map { folder ->
                                        folder.copy(channels = folder.channels.map {
                                            if (it.login == normalized) it.copy(unreadCount = it.unreadCount + 1) else it
                                        })
                                    }
                                )
                            }
                            mentionRepository.saveMention(entry)
                        }
                    }
                } catch (e: Exception) {
                    Napier.w("Mention scan failed for $normalized: ${e.message}", tag = TAG)
                }
            }
        }
    }

    private class MentionSelf(val userId: String, val login: String, val displayName: String)

    private fun checkMention(message: ChatMessage, login: String, displayName: String, rules: List<HighlightRule>): Boolean {
        val match = MentionMatcher.match(
            text = message.message,
            login = login,
            displayName = displayName,
            replyParentLogin = message.replyParentUserLogin,
            replyParentDisplayName = message.replyParentDisplayName,
            rules = rules
        ) ?: return false
        return when (match) {
            MentionMatcher.Match.OwnName -> rules.firstOrNull { it.id == HighlightRule.USERNAME_RULE.id }?.showInMentions != false
            is MentionMatcher.Match.Rule -> match.rule.showInMentions
        }
    }

    private fun observePlatformTabs() {
        viewModelScope.launch {
            state.map { st -> st.openChannels.mapNotNullTo(HashSet()) { tab -> tab.login.takeUnless(ChannelRef::isTwitchKey) } }
                .distinctUntilChanged()
                .collect(platformTabs::sync)
        }
    }

    override fun onCleared() {
        platformTabs.close()
        viewModelScope.launch { sevenTvEventApi.disconnect() }
        super.onCleared()
    }

    private fun refreshChannelMuteFlags() {
        update { state ->
            state.copy(
                openChannels = state.openChannels.map {
                    it.copy(notificationsMuted = mentionMuteRepository.isChannelMuted(it.login))
                },
                unfolderedChannels = state.unfolderedChannels.map {
                    it.copy(notificationsMuted = mentionMuteRepository.isChannelMuted(it.login))
                },
                folders = state.folders.map { folder ->
                    folder.copy(
                        channels = folder.channels.map {
                            it.copy(notificationsMuted = mentionMuteRepository.isChannelMuted(it.login))
                        }
                    )
                }
            )
        }
    }

}
