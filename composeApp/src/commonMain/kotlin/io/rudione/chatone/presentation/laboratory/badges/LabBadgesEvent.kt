package io.rudione.chatone.presentation.laboratory.badges

import io.rudione.chatone.base.UiEvent
import io.rudione.chatone.domain.laboratory.badges.BadgeFilter

sealed interface LabBadgesEvent : UiEvent {
    data class SelectFilter(val filter: BadgeFilter) : LabBadgesEvent
    data class Toggle(val key: String) : LabBadgesEvent
    data object Refresh : LabBadgesEvent
}
