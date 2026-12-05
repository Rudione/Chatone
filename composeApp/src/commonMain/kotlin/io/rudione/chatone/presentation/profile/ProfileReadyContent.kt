package io.rudione.chatone.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.rudione.chatone.domain.profile.ChannelProfile
import io.rudione.chatone.presentation.chat.rememberSevenTvCosmetic
import io.rudione.chatone.presentation.chat.roles.rememberUserRoles
import kotlinx.coroutines.launch

@Immutable
internal class ProfileFeedActions(
    val onClipFilters: () -> Unit,
    val onVideoFilters: () -> Unit,
    val onMoreClips: () -> Unit,
    val onMoreVideos: () -> Unit,
    val onRetryClips: () -> Unit,
    val onRetryVideos: () -> Unit
)

@Composable
internal fun ProfileReadyContent(
    state: ChannelProfileState,
    profile: ChannelProfile,
    header: ProfileHeaderState,
    pager: PagerState,
    pinnedTop: Dp,
    headerActions: ProfileHeaderActions,
    contentActions: ProfileContentActions,
    feedActions: ProfileFeedActions
) {
    val scope = rememberCoroutineScope()
    val sevenTv = rememberSevenTvCosmetic(profile.id)
    val roles = rememberUserRoles(profile.id, profile.login)
    val accent = profile.accentColor(MaterialTheme.colorScheme.primary)
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    ProfileCollapsingLayout(
        state = header,
        pinnedTop = pinnedTop,
        modifier = Modifier.fillMaxSize(),
        header = {
            Column(Modifier.fillMaxWidth()) {
                ProfileBanner(profile, accent) { -header.offset }
                Box(Modifier.padding(horizontal = GridGutter)) {
                    ProfileIdentity(profile, sevenTv, state.isOwn, state.follow, headerActions)
                }
            }
        },
        tabs = {
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 8.dp)) {
                ProfileTabs(
                    selected = ProfileTab.entries[pager.currentPage],
                    onSelect = { tab -> scope.launch { pager.animateScrollToPage(tab.ordinal) } }
                )
            }
        },
        pages = {
            ProfilePager(pager, bottomInset) { tab ->
                when (tab) {
                    ProfileTab.HOME -> homeSection(state, contentActions)
                    ProfileTab.ABOUT -> aboutSection(state, contentActions)
                    ProfileTab.CLIPS -> clipsSection(
                        state,
                        onOpenFilters = feedActions.onClipFilters,
                        onLoadMore = feedActions.onMoreClips,
                        onRetry = feedActions.onRetryClips,
                        onOpenClip = contentActions.onOpenClip
                    )
                    ProfileTab.VIDEOS -> videosSection(
                        state,
                        onOpenFilters = feedActions.onVideoFilters,
                        onLoadMore = feedActions.onMoreVideos,
                        onRetry = feedActions.onRetryVideos,
                        onOpenVideo = contentActions.onOpenVideo
                    )
                    ProfileTab.DOSSIER -> dossierSection(state, sevenTv, contentActions)
                    ProfileTab.ROLES -> rolesSection(roles, contentActions)
                }
            }
        }
    )
}
