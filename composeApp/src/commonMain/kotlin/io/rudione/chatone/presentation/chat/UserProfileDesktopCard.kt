package io.rudione.chatone.presentation.chat

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import io.rudione.chatone.presentation.chat.timeline.rememberTimelineSource
import io.rudione.chatone.presentation.chat.timeline.profileAuthor
import io.rudione.chatone.presentation.chat.timeline.isBrowsingSeparately
import io.rudione.chatone.presentation.chat.timeline.RemoteHistoryPager
import io.rudione.chatone.presentation.chat.timeline.ProfileTimelineFeed
import io.rudione.chatone.presentation.chat.timeline.rememberProfileFeedViewport
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.profile_note_placeholder
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.rudione.chatone.data.repository.ThirdPartyBadgeRepository
import io.rudione.chatone.data.repository.UserNoteRepository
import io.rudione.chatone.domain.model.Badge
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.model.HighlightRule
import io.rudione.chatone.domain.model.SevenTvCosmetics
import io.rudione.chatone.presentation.chat.roles.UserRolesTab
import androidx.compose.foundation.layout.fillMaxSize
import org.koin.compose.koinInject

internal data class ProfileCardData(
    val userId: String,
    val username: String,
    val displayName: String,
    val color: String?,
    val avatarUrl: String,
    val badges: List<Badge>,
    val sevenTvBadge: SevenTvCosmetics.Badge?,
    val isBroadcaster: Boolean,
    val isModerator: Boolean,
    val isVip: Boolean,
    val isSubscriber: Boolean,
    val isBanned: Boolean = false,
    val moderatable: Boolean = false
)

internal data class ProfileCardCallbacks(
    val onBlock: () -> Unit,
    val onUnblock: () -> Unit,
    val onTimeout: (Int) -> Unit,
    val onBan: () -> Unit,
    val onUnban: () -> Unit,
    val onMod: () -> Unit,
    val onUnmod: () -> Unit,
    val onVip: () -> Unit,
    val onUnvip: () -> Unit,
    val onWhisper: () -> Unit,
    val onOpenChannel: (String) -> Unit,
    val onDetach: (() -> Unit)?,
    val onDismiss: () -> Unit,
    val onEditProfile: (() -> Unit)? = null
)

@Composable
internal fun UserProfileDesktopCard(
    data: ProfileCardData,
    profileState: UserProfileState,
    sessionMessages: List<DisplayMessage.PrivMsg>,
    highlightRules: List<HighlightRule>,
    chatFontSizeSp: Float,
    canModerate: Boolean,
    canManageRoles: Boolean,
    isBlocked: Boolean,
    mentionsMuted: Boolean,
    onToggleMentionMute: () -> Unit,
    noteRepository: UserNoteRepository,
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    callbacks: ProfileCardCallbacks
) {
    var selectedTab by remember(data.userId) { mutableStateOf(ProfileCardTab.Messages) }
    val showHistory = canModerate &&
            (profileState.isModerationHistoryLoading || profileState.moderationHistory.totalActions > 0)
    val activeTab = if (selectedTab == ProfileCardTab.ModHistory && !showHistory) ProfileCardTab.Messages
    else selectedTab
    var notesOpen by remember(data.userId) { mutableStateOf(false) }
    var archiveSearchOpen by remember(data.userId) { mutableStateOf(false) }
    val banState = rememberProfileBanState(data.userId, data.isBanned)
    val archive = profileState.archive
    val feedViewport = rememberProfileFeedViewport(data.userId)
    var noteText by remember(data.userId) { mutableStateOf(noteRepository.getNote(data.userId) ?: "") }

    val sevenTv = rememberSevenTvCosmetic(data.userId)

    val badgeRepository: ThirdPartyBadgeRepository = koinInject()
    val ffzBadges by badgeRepository.ffzByLogin.collectAsState()
    val bttvBadges by badgeRepository.bttvByUserId.collectAsState()

    val chatoneBadge = rememberEquippedChatoneBadge(data.userId)
    val activeSevenTvBadge = if (sevenTv != null) sevenTv.badge else data.sevenTvBadge
    val badgeItems = remember(
        data.userId, data.badges, profileState.gqlBadges, data.sevenTvBadge,
        ffzBadges, bttvBadges, profileState.accountBadges, activeSevenTvBadge, chatoneBadge
    ) {
        buildProfileBadges(
            chatBadges = data.badges,
            gqlBadges = profileState.gqlBadges,
            sevenTvBadge = activeSevenTvBadge,
            thirdPartyBadges = buildList {
                ffzBadges[data.username.lowercase()]?.let { addAll(it) }
                bttvBadges[data.userId]?.let { add(it) }
            },
            accountBadges = profileState.accountBadges,
            chatoneBadge = chatoneBadge
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxWidth < PROFILE_CARD_COMPACT_WIDTH
        val feedFontSize = if (compact) (chatFontSizeSp * 0.85f).coerceAtLeast(10f)
        else chatFontSizeSp

        Column(modifier = Modifier.fillMaxSize()) {
            ProfileCardHeader(
                data = data,
                dossier = profileState.dossier,
                followedAt = profileState.followedAt,
                badges = badgeItems,
                compact = compact,
                sevenTv = sevenTv,
                previousNames = profileState.previousNames,
                isPinned = isPinned,
                onTogglePin = onTogglePin,
                onDetach = callbacks.onDetach,
                onDismiss = callbacks.onDismiss,
                onEdit = callbacks.onEditProfile
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            ProfileQuickActions(
                canModerate = canModerate,
                canManageRoles = canManageRoles,
                targetIsBroadcaster = data.isBroadcaster,
                targetIsModerator = data.isModerator,
                targetIsVip = data.isVip,
                isBlocked = isBlocked,
                mentionsMuted = mentionsMuted,
                noteFilled = noteText.isNotBlank(),
                notesOpen = notesOpen,
                compact = compact,
                onToggleNotes = { notesOpen = !notesOpen },
                onToggleMentionMute = onToggleMentionMute,
                onBlockToggle = { if (isBlocked) callbacks.onUnblock() else callbacks.onBlock() },
                onWhisper = callbacks.onWhisper,
                onMod = callbacks.onMod,
                onUnmod = callbacks.onUnmod,
                onVip = callbacks.onVip,
                onUnvip = callbacks.onUnvip
            )

            if (notesOpen) {
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    CompactModField(
                        value = noteText,
                        onValueChange = { updated ->
                            noteText = updated
                            if (updated.isNotBlank()) noteRepository.saveNote(data.userId, updated)
                            else noteRepository.deleteNote(data.userId)
                        },
                        placeholder = stringResource(Res.string.profile_note_placeholder),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (data.moderatable) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
                ProfileModerationStrip(
                    canModerate = true,
                    targetIsBroadcaster = data.isBroadcaster,
                    targetBanned = banState.resolve(data.isBanned, profileState.moderationHistory.endsBanned),
                    compact = compact,
                    onTimeout = { seconds ->
                        banState.lifted()
                        callbacks.onTimeout(seconds)
                    },
                    onBan = callbacks.onBan,
                    onUnban = {
                        banState.lifted()
                        callbacks.onUnban()
                    }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            ProfileCardTabRow(
                selected = activeTab,
                onSelect = { selectedTab = it },
                messagesCount = sessionMessages.size + profileState.localHistory.size +
                        profileState.remoteHistory.size,
                historyCount = profileState.moderationHistory.totalActions,
                showHistory = showHistory,
                compact = compact,
                trailingReserve = if (activeTab == ProfileCardTab.Messages && archive.isSupported) ARCHIVE_CONTROLS_COLLAPSED_WIDTH else 0.dp,
                trailing = { inlineWidth ->
                    if (activeTab == ProfileCardTab.Messages) {
                        ProfileArchiveControls(
                            archive = archive,
                            inlineWidth = inlineWidth,
                            searchExpanded = archiveSearchOpen,
                            onToggleSearch = {
                                if (archiveSearchOpen && archive.isSearching) archive.updateQuery("")
                                archiveSearchOpen = !archiveSearchOpen
                            },
                            visibleMonth = feedViewport.visibleMonth
                        )
                    }
                },
                below = { collapsed ->
                    if (collapsed) {
                        ProfileArchiveSearchBar(
                            archive = archive,
                            visible = activeTab == ProfileCardTab.Messages && (archiveSearchOpen || archive.isSearching)
                        )
                    }
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f))
            ) {
                when (activeTab) {
                    ProfileCardTab.Messages -> if (profileState.archive.isBrowsingSeparately) {
                        ProfileArchiveFeed(
                            archive = profileState.archive,
                            displayName = data.displayName,
                            nameColor = rememberNickColors().of(data.color, data.username),
                            modifier = Modifier.fillMaxSize(),
                            viewport = feedViewport
                        )
                    } else ProfileTimelineFeed(
                        source = rememberTimelineSource(
                            session = sessionMessages,
                            local = profileState.localHistory,
                            remote = profileState.remoteHistory,
                            pager = RemoteHistoryPager(
                                canLoad = profileState.canLoadHistory,
                                hasMore = profileState.hasMoreHistory,
                                isLoading = profileState.isHistoryLoading,
                                loadMore = profileState::loadMoreHistory
                            ),
                            archive = profileState.archive
                        ),
                        author = remember(sessionMessages, data.userId) {
                            profileAuthor(sessionMessages, data.userId, data.username, data.displayName, data.color, profileState.channelLogin)
                        },
                        nameColor = rememberNickColors().of(data.color, data.username),
                        fontSizeSp = feedFontSize,
                        modifier = Modifier.fillMaxSize(),
                        viewport = feedViewport
                    )

                    ProfileCardTab.Dossier -> UserDossierTab(
                        dossier = profileState.dossier,
                        isLoading = profileState.isDossierLoading,
                        subAge = profileState.subAge,
                        sevenTv = sevenTv,
                        presence = profileState.presence,
                        onOpenChannel = callbacks.onOpenChannel,
                        modifier = Modifier.fillMaxSize()
                    )

                    ProfileCardTab.Roles -> UserRolesTab(
                        state = profileState.roles,
                        onOpenChannel = callbacks.onOpenChannel,
                        modifier = Modifier.fillMaxSize()
                    )

                    ProfileCardTab.ModHistory -> ModerationHistoryTab(
                        history = profileState.moderationHistory,
                        isLoading = profileState.isModerationHistoryLoading
                    )
                }
            }
        }
    }
}
