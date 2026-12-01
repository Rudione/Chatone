package io.rudione.chatone.presentation.broadcast

import io.rudione.chatone.base.UIEffect
import io.rudione.chatone.base.UiEvent
import io.rudione.chatone.base.UiState
import io.rudione.chatone.domain.broadcast.BroadcastDenial
import io.rudione.chatone.domain.broadcast.BroadcastLive
import io.rudione.chatone.domain.broadcast.BroadcastPatch
import io.rudione.chatone.domain.broadcast.BroadcastRules
import io.rudione.chatone.domain.broadcast.BroadcastSettings
import io.rudione.chatone.domain.broadcast.ContentLabel
import io.rudione.chatone.domain.broadcast.patchTo
import io.rudione.chatone.domain.profile.StreamCategory
import io.rudione.chatone.presentation.components.workspace.ToastTone
import io.rudione.chatone.presentation.text.UiText

enum class DashboardPhase { LOADING, READY, DENIED, FAILED }

enum class TagHint { INVALID, DUPLICATE, FULL }

data class StreamDashboardState(
    val channelId: String,
    val channelLogin: String,
    val phase: DashboardPhase = DashboardPhase.LOADING,
    val denial: BroadcastDenial? = null,
    val base: BroadcastSettings? = null,
    val draft: BroadcastSettings? = null,
    val categoryQuery: String = "",
    val categoryResults: List<StreamCategory> = emptyList(),
    val searching: Boolean = false,
    val tagInput: String = "",
    val tagHint: TagHint? = null,
    val saving: Boolean = false,
    val savedPulse: Int = 0,
    val markerText: String = "",
    val markerBusy: Boolean = false,
    val live: BroadcastLive? = null
) : UiState {
    val patch: BroadcastPatch
        get() {
            val from = base ?: return BroadcastPatch()
            val to = draft ?: return BroadcastPatch()
            return from.patchTo(to)
        }

    val canSave: Boolean
        get() = !saving && draft?.let(BroadcastRules::canSave) == true && !patch.isEmpty
}

sealed interface StreamDashboardEvent : UiEvent {
    data class EditTitle(val value: String) : StreamDashboardEvent
    data class SearchCategory(val query: String) : StreamDashboardEvent
    data class PickCategory(val category: StreamCategory) : StreamDashboardEvent
    data class EditTagInput(val value: String) : StreamDashboardEvent
    data object AddTag : StreamDashboardEvent
    data class RemoveTag(val tag: String) : StreamDashboardEvent
    data class PickLanguage(val code: String) : StreamDashboardEvent
    data class ToggleLabel(val label: ContentLabel) : StreamDashboardEvent
    data class SetBranded(val value: Boolean) : StreamDashboardEvent
    data class EditMarker(val value: String) : StreamDashboardEvent
    data object PlaceMarker : StreamDashboardEvent
    data object Reset : StreamDashboardEvent
    data object Save : StreamDashboardEvent
    data object Retry : StreamDashboardEvent
}

sealed interface StreamDashboardEffect : UIEffect {
    data class Toast(val message: UiText, val tone: ToastTone) : StreamDashboardEffect
}
