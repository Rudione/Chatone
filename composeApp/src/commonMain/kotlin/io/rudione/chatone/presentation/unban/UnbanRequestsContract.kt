package io.rudione.chatone.presentation.unban

import io.rudione.chatone.base.UIEffect
import io.rudione.chatone.base.UiEvent
import io.rudione.chatone.base.UiState
import io.rudione.chatone.domain.unban.ChatHistoryLine
import io.rudione.chatone.domain.unban.ModeratorComment
import io.rudione.chatone.domain.unban.UnbanFilter
import io.rudione.chatone.domain.unban.UnbanRequest
import io.rudione.chatone.domain.unban.UnbanRequestContext
import io.rudione.chatone.presentation.text.UiText

enum class UnbanDetailTab { MESSAGES, COMMENTS }

data class UnbanHistory<T>(
    val items: List<T> = emptyList(),
    val cursor: String? = null,
    val hasMore: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false
)

data class UnbanDetail(
    val requestId: String,
    val context: UnbanRequestContext? = null,
    val tab: UnbanDetailTab = UnbanDetailTab.MESSAGES,
    val messages: UnbanHistory<ChatHistoryLine> = UnbanHistory(loading = true),
    val comments: UnbanHistory<ModeratorComment> = UnbanHistory(loading = true),
    val note: String = "",
    val commentDraft: String = "",
    val sendingComment: Boolean = false
)

data class UnbanRequestsState(
    val channelId: String,
    val channelLogin: String,
    val filter: UnbanFilter = UnbanFilter.PENDING,
    val requests: List<UnbanRequest> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val cursor: String? = null,
    val failed: Boolean = false,
    val detail: UnbanDetail? = null,
    val resolving: Map<String, Boolean> = emptyMap(),
    val fresh: Set<String> = emptySet(),
    val lingering: Set<String> = emptySet()
) : UiState {
    val visible: List<UnbanRequest>
        get() = requests.filter { request ->
            request.id in lingering || when (filter) {
                UnbanFilter.PENDING -> !request.status.isResolved
                UnbanFilter.RESOLVED -> request.status.isResolved
            }
        }

    val pendingCount: Int get() = requests.count { !it.status.isResolved }

    val selected: UnbanRequest? get() = detail?.let { d -> requests.firstOrNull { it.id == d.requestId } }
}

sealed interface UnbanRequestsEvent : UiEvent {
    data class SelectFilter(val filter: UnbanFilter) : UnbanRequestsEvent
    data class Select(val requestId: String) : UnbanRequestsEvent
    data object CloseDetail : UnbanRequestsEvent
    data object Refresh : UnbanRequestsEvent
    data object LoadMore : UnbanRequestsEvent
    data class SelectTab(val tab: UnbanDetailTab) : UnbanRequestsEvent
    data object LoadMoreHistory : UnbanRequestsEvent
    data class EditNote(val text: String) : UnbanRequestsEvent
    data class EditComment(val text: String) : UnbanRequestsEvent
    data object SendComment : UnbanRequestsEvent
    data class Resolve(val approve: Boolean) : UnbanRequestsEvent
}

sealed interface UnbanRequestsEffect : UIEffect {
    data class ShowError(val message: UiText) : UnbanRequestsEffect
    data class Resolved(val approved: Boolean, val userName: String) : UnbanRequestsEffect
}
